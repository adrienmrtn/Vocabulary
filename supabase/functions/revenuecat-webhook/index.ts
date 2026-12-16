// Edge Function: revenuecat-webhook
//
// Receives RevenueCat's webhooks and keeps them in public.subscription_events,
// so the database knows every trial, renewal, cancellation and refund, and the
// revenue, without relying on the app. A trigger then links each event to its
// install (the attribute "install_id" the app sets in RevenueCat, or the
// RevenueCat user id the app reports) and updates the install's subscription
// columns.
//
// Authentication: RevenueCat sends the Authorization header set in its
// dashboard: "Bearer <REVENUECAT_WEBHOOK_SECRET>" (or the secret alone). Deployed
// with verify_jwt = false (RevenueCat has no Supabase JWT).
//
// Idempotent: an event already received (same event.id) is ignored. Always 200
// once the event is stored or known, so RevenueCat does not send it again.

import { createClient } from "jsr:@supabase/supabase-js@2";

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

type Attribute = { value?: string; updated_at_ms?: number };

type RcEvent = {
  id?: string;
  type?: string;
  app_user_id?: string;
  original_app_user_id?: string;
  aliases?: string[];
  product_id?: string;
  entitlement_ids?: string[] | null;
  period_type?: string;
  store?: string;
  environment?: string;
  price?: number | null;
  currency?: string | null;
  price_in_purchased_currency?: number | null;
  takehome_percentage?: number | null;
  country_code?: string | null;
  offer_code?: string | null;
  cancel_reason?: string | null;
  expiration_reason?: string | null;
  is_trial_conversion?: boolean | null;
  renewal_number?: number | null;
  presented_offering_id?: string | null;
  transaction_id?: string | null;
  original_transaction_id?: string | null;
  purchased_at_ms?: number | null;
  expiration_at_ms?: number | null;
  event_timestamp_ms?: number;
  subscriber_attributes?: Record<string, Attribute> | null;
};

Deno.serve(async (req) => {
  if (req.method !== "POST") {
    return json({ error: "method_not_allowed" }, 405);
  }

  const secret = Deno.env.get("REVENUECAT_WEBHOOK_SECRET");
  if (!secret) {
    return json({ error: "webhook_secret_not_configured" }, 503);
  }
  // "Bearer <secret>", with any case for "Bearer", or the secret alone. Every
  // space and line break inside is ignored: a secret pasted over several
  // lines keeps its line breaks in Supabase but has spaces in RevenueCat.
  const auth = (req.headers.get("authorization") ?? "").trim();
  const key = secret.replace(/\s+/g, "");
  const token = (/^bearer\s+/i.test(auth) ? auth.replace(/^bearer\s+/i, "") : auth).replace(/\s+/g, "");
  if (!timingSafeEqual(token, key)) {
    // Never a value: lengths, where the two first differ, which kinds of
    // characters each holds and a short digest of each, enough to see what is wrong.
    let firstDiff = 0;
    while (firstDiff < Math.min(token.length, key.length) && token[firstDiff] === key[firstDiff]) firstDiff++;
    console.warn(JSON.stringify({
      unauthorised: true,
      header_present: auth.length > 0,
      bearer_prefix: /^bearer\s+/i.test(auth),
      token_length: token.length,
      secret_length: key.length,
      first_difference_at: firstDiff,
      token_kinds: kinds(token),
      secret_kinds: kinds(key),
      token_digest: await digest(token),
      secret_digest: await digest(key),
    }));
    return json({ error: "unauthorised" }, 401);
  }

  let body: { event?: RcEvent };
  try {
    body = await req.json();
  } catch {
    return json({ error: "invalid_json" }, 400);
  }
  const event = body.event;
  if (!event?.id || !event.type || !event.event_timestamp_ms) {
    return json({ error: "invalid_event" }, 400);
  }

  const attributes = event.subscriber_attributes ?? {};
  const attribute = (key: string) => {
    const value = attributes[key]?.value;
    return typeof value === "string" && value.length > 0 ? value : null;
  };

  const aliases = Array.isArray(event.aliases) ? event.aliases : [];
  const installId = [attribute("install_id")].find((v) => v && UUID.test(v)) ?? null;
  const userId =
    [attribute("supabase_user_id"), event.app_user_id, event.original_app_user_id, ...aliases].find(
      (candidate) => typeof candidate === "string" && UUID.test(candidate),
    ) ?? null;

  const row = {
    rc_event_id: event.id,
    type: event.type,
    install_id: installId,
    user_id: userId,
    app_user_id: event.app_user_id ?? null,
    original_app_user_id: event.original_app_user_id ?? null,
    aliases,
    product_id: event.product_id ?? null,
    entitlement_ids: Array.isArray(event.entitlement_ids) ? event.entitlement_ids : [],
    period_type: event.period_type ?? null,
    store: event.store ?? null,
    environment: event.environment ?? null,
    price: event.price ?? null,
    currency: event.currency ?? null,
    price_in_purchased_currency: event.price_in_purchased_currency ?? null,
    takehome_percentage: event.takehome_percentage ?? null,
    country_code: event.country_code ?? null,
    offer_code: event.offer_code ?? null,
    cancel_reason: event.cancel_reason ?? null,
    expiration_reason: event.expiration_reason ?? null,
    is_trial_conversion: event.is_trial_conversion ?? null,
    renewal_number: event.renewal_number ?? null,
    presented_offering_id: event.presented_offering_id ?? null,
    transaction_id: event.transaction_id ?? null,
    original_transaction_id: event.original_transaction_id ?? null,
    purchased_at: msToIso(event.purchased_at_ms),
    expiration_at: msToIso(event.expiration_at_ms),
    event_ts: msToIso(event.event_timestamp_ms),
    attributes,
    raw: body,
  };

  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
  const { error } = await admin
    .from("subscription_events")
    .upsert(row, { onConflict: "rc_event_id", ignoreDuplicates: true });

  if (error) {
    console.error("subscription_events insert failed", error.message);
    return json({ error: "storage_failed" }, 500);
  }
  return json({ ok: true }, 200);
});

/** Which kinds of characters a text holds, without the text. */
function kinds(text: string): string {
  const found = [
    /[a-z]/.test(text) && "lower",
    /[A-Z]/.test(text) && "upper",
    /[0-9]/.test(text) && "digit",
    /[^A-Za-z0-9]/.test(text) && `other(${[...new Set(text.replace(/[A-Za-z0-9]/g, ""))].map((c) => c.codePointAt(0)!.toString(16)).join(",")})`,
  ];
  return found.filter(Boolean).join("+");
}

/** The first 8 hex digits of the text's SHA-256: tells two texts apart, gives nothing away. */
async function digest(text: string): Promise<string> {
  const hash = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(hash)].slice(0, 4).map((b) => b.toString(16).padStart(2, "0")).join("");
}

function msToIso(ms: number | null | undefined): string | null {
  if (typeof ms !== "number" || !Number.isFinite(ms)) return null;
  return new Date(ms).toISOString();
}

function timingSafeEqual(a: string, b: string): boolean {
  const enc = new TextEncoder();
  const x = enc.encode(a);
  const y = enc.encode(b);
  if (x.length !== y.length) return false;
  let diff = 0;
  for (let i = 0; i < x.length; i++) diff |= x[i] ^ y[i];
  return diff === 0;
}

function json(body: unknown, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}
