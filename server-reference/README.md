# Play Integrity server (Cloud Functions)

Functions: `issueIntegrityNonce`, `verifyIntegrityToken`. Client: `app/.../security/IntegrityVerifier.kt`.

## Deploy (once)
1. Firebase console: create the Firestore database (Native mode) and enable **App Check** with the **Play Integrity** provider for the Android app.
2. Google Cloud console (project `frame-out`): enable **Play Integrity API**. Play Console > App integrity: link the same Cloud project.
3. Firestore > Indexes > TTL: add a policy on field `expiresAt` for collection groups `integrityNonces` and `integrityRate`.
4. `cp .env.example .env`, fill `CERT_SHA256`.
5. `npm install && firebase deploy --only functions,firestore:rules` (Blaze plan is required for Cloud Functions).
6. Check in `gradle.properties` that `integrityCloudProject` is the Cloud project number linked in Play Console.

## Behaviour
- Store build only (`-PstoreBuild=true`). Debug builds are not App Check enrolled and simply fail open.
- Offline = no penalty. Two consecutive `isGenuine=false`, or 8 consecutive failures while the device is online, but only after the server has answered at least once on that install, make Pro session-only.
- `REQUIRE_LICENSED` is on by default (set `REQUIRE_LICENSED=false` to disable); `REQUIRE_STRONG` stays off by default.
- Watch the function logs for `integrity rejected` and the `failed` array to see which check fails.

## Telemetry before enforcement
Each verification logs `integrity telemetry` with `tier` (0 failed, 1 basic, 2 device, 3 strong), device labels, app access risk, Play Protect state and recent device activity. Review these logs for a few weeks before turning on `REQUIRE_STRONG` or acting on any extra signal. In Play Console > App integrity, opt in to the additional device labels, app access risk, Play Protect and recent device activity verdicts, otherwise those fields stay empty.
