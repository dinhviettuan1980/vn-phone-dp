import { eq, sql } from "drizzle-orm";
import { db } from "../db/client.js";
import { phoneNumbers, phoneIdentities, phoneObservations, rawDocuments } from "../db/schema.js";
import { normalizeVietnamPhone } from "../normalizers/vietnamPhone.js";
import { getSpamSummary } from "./spamReports.js";
import type { PhoneLookupResponse } from "@phoneintel/shared-types";

const NO_SPAM_REPORTS = { report_count: 0, distinct_reporters: 0, risk_level: "NONE" as const, top_category: null };

export async function lookupPhone(rawInput: string): Promise<PhoneLookupResponse> {
  const normalized = normalizeVietnamPhone(rawInput);

  if (!normalized.normalized) {
    return {
      phone: { raw_input: rawInput, normalized: null, type: normalized.type, valid: false },
      statistics: { observation_count: 0, source_count: 0, first_seen_at: null, last_seen_at: null },
      identities: [],
      spam: NO_SPAM_REPORTS,
    };
  }

  const spamSummary = await getSpamSummary(normalized.normalized);
  const spam = {
    report_count: spamSummary.reportCount,
    distinct_reporters: spamSummary.distinctReporters,
    risk_level: spamSummary.riskLevel,
    top_category: spamSummary.topCategory,
  };

  const [phoneRow] = await db
    .select()
    .from(phoneNumbers)
    .where(eq(phoneNumbers.phoneE164, normalized.normalized))
    .limit(1);

  if (!phoneRow) {
    return {
      phone: { raw_input: rawInput, normalized: normalized.normalized, type: normalized.type, valid: normalized.valid },
      statistics: { observation_count: 0, source_count: 0, first_seen_at: null, last_seen_at: null },
      identities: [],
      spam,
    };
  }

  const [sourceCountRow] = await db
    .select({ count: sql<number>`count(distinct ${rawDocuments.sourceId})` })
    .from(phoneObservations)
    .innerJoin(rawDocuments, eq(phoneObservations.rawDocumentId, rawDocuments.id))
    .where(eq(phoneObservations.phoneNormalized, normalized.normalized));

  const identities = await db
    .select()
    .from(phoneIdentities)
    .where(eq(phoneIdentities.phoneNumberId, phoneRow.id))
    .orderBy(sql`${phoneIdentities.confidence} desc`);

  return {
    phone: {
      raw_input: rawInput,
      normalized: phoneRow.phoneE164,
      type: phoneRow.phoneType,
      valid: normalized.valid,
    },
    statistics: {
      observation_count: phoneRow.observationCount,
      source_count: Number(sourceCountRow?.count ?? 0),
      first_seen_at: phoneRow.firstSeenAt.toISOString(),
      last_seen_at: phoneRow.lastSeenAt.toISOString(),
    },
    identities: identities.map((i) => ({
      name: i.displayName,
      type: i.identityType,
      category: i.category,
      confidence: Number(i.confidence),
      evidence_count: i.evidenceCount,
      status: i.status,
    })),
    spam,
  };
}

export async function searchPhones(query: string, limit = 20) {
  const like = `%${query.replace(/\D/g, "")}%`;
  return db
    .select({
      phoneE164: phoneNumbers.phoneE164,
      phoneType: phoneNumbers.phoneType,
      observationCount: phoneNumbers.observationCount,
    })
    .from(phoneNumbers)
    .where(sql`${phoneNumbers.nationalNumber} LIKE ${like}`)
    .limit(limit);
}

export interface PhoneListItem {
  phone_e164: string;
  phone_type: string;
  observation_count: number;
  last_seen_at: string;
  top_name: string | null;
  top_category: string | null;
  top_confidence: number | null;
}

/**
 * Browsable list of every collected phone number with its best identity
 * (highest confidence), for the web "Danh sách" tab. `q` matches digits in
 * the number or a substring of any identity name (case/diacritic-sensitive
 * ILIKE). Paginated; `total` is the filtered count.
 */
export async function listPhones(opts: { q?: string; limit?: number; offset?: number }) {
  const limit = Math.min(Math.max(opts.limit ?? 50, 1), 200);
  const offset = Math.max(opts.offset ?? 0, 0);
  const q = opts.q?.trim() ?? "";
  const digits = q.replace(/\D/g, "");

  const where = q
    ? sql`where (${digits ? sql`p.national_number like ${"%" + digits + "%"} or ` : sql``}exists (
        select 1 from phone_identities pi2
        where pi2.phone_number_id = p.id and pi2.display_name ilike ${"%" + q + "%"}))`
    : sql``;

  const rows = await db.execute(sql`
    select p.phone_e164, p.phone_type, p.observation_count, p.last_seen_at,
           best.display_name as top_name, best.category as top_category, best.confidence as top_confidence,
           count(*) over () as total
    from phone_numbers p
    left join lateral (
      select display_name, category, confidence from phone_identities pi
      where pi.phone_number_id = p.id
      order by (pi.display_name ilike 'unknown%'), pi.confidence desc, pi.evidence_count desc
      limit 1
    ) best on true
    ${where}
    order by (best.display_name is null or best.display_name ilike 'unknown%'), p.observation_count desc, p.phone_e164
    limit ${limit} offset ${offset}
  `);

  const list = (rows as unknown as { rows?: Record<string, unknown>[] }).rows ?? (rows as unknown as Record<string, unknown>[]);
  const total = list.length ? Number(list[0].total) : 0;
  const items: PhoneListItem[] = list.map((r) => ({
    phone_e164: String(r.phone_e164),
    phone_type: String(r.phone_type),
    observation_count: Number(r.observation_count),
    last_seen_at: new Date(r.last_seen_at as string).toISOString(),
    top_name: (r.top_name as string | null) ?? null,
    top_category: (r.top_category as string | null) ?? null,
    top_confidence: r.top_confidence == null ? null : Number(r.top_confidence),
  }));
  return { total, limit, offset, items };
}
