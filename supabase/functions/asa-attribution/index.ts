// Edge Function: asa-attribution
//
// The app sends its Apple Search Ads attribution token (AdServices framework)
// with its install id; this function asks Apple which campaign, ad group and
// keyword brought the install, and keeps the answer in public.installs
// (attribution, attribution_at). Apple answers "attribution": false for an
// install that did not come from a Search Ads campaign.
//
// Apple may not know yet in the first minutes: the function then answers
// {"status": "pending"} and the app tries again at its next launch. The token
// itself is valid for 24 hours; the app asks the system for a new one each time.
//
// Deployed with verify_jwt = false: the app calls it with the publishable key,
// signed in or not. It only ever writes the two attribution columns of the
// install named in the request.

import { createClient } from "jsr:@supabase/supabase-js@2";

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

Deno.serve(async (req) => {
  if (req.method !== "POST") {
    return json({ status: "error", error: "method_not_allowed" }, 405);
  }

  let body: { install_id?: string; token?: string };
  try {
    body = await req.json();
  } catch {
    return json({ status: "error", error: "invalid_json" }, 400);
  }
  const installId = body.install_id ?? "";
  const token = body.token ?? "";
  if (!UUID.test(installId) || token.length < 10 || token.length > 8192) {
    return json({ status: "error", error: "invalid_request" }, 400);
  }

  let apple: Response;
  try {
    apple = await fetch("https://api-adservices.apple.com/api/v1/", {
      method: "POST",
      headers: { "Content-Type": "text/plain" },
      body: token,
    });
  } catch (error) {
    console.error("adservices unreachable", String(error));
    return json({ status: "pending" }, 200);
  }

  // 404: Apple does not have the record yet. 5xx: try again later too.
  if (apple.status === 404 || apple.status >= 500) {
    return json({ status: "pending" }, 200);
  }
  // 400: the token is invalid or expired. Nothing more to learn from it.
  if (!apple.ok) {
    return json({ status: "invalid", code: apple.status }, 200);
  }

  let attribution: Record<string, unknown>;
  try {
    attribution = await apple.json();
  } catch {
    return json({ status: "pending" }, 200);
  }

  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
  const { error } = await admin
    .from("installs")
    .upsert(
      { install_id: installId, attribution, attribution_at: new Date().toISOString() },
      { onConflict: "install_id" },
    );
  if (error) {
    console.error("installs attribution update failed", error.message);
    return json({ status: "pending" }, 200);
  }
  return json({ status: "ok", attribution: attribution.attribution === true }, 200);
});

function json(body: unknown, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}
