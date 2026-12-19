# TrackHub Android 3.0 integration reference

## Android 3.0.9

Check [consent defaults](#consent-defaults) before running these examples.
`savedGoogleConsent` is the complete snapshot from your app. Use one startup
path. On first install, handle a missing or late referrer. Validate the route
and navigate at most once. Keep a usable default screen if there is no link.

Includes first-install delivery ordering, durable late Firebase identity updates,
shared Install Referrer readiness, and bounded payload/storage crash containment.
Subsequent events wait in the durable queue until the initial install is queued;
network retries preserve the original first-open timestamp.


Adds independent OpenAI destination consent. With JitPack in your repositories,
use `com.github.Alexander-kuksa:trackhub-android:3.0.9`. Configure
`TrackHubConfig.openAiAdsConsent` with actual host/CMP decisions:

```kotlin
// First Activity, before the app's single TrackHub.start owner runs.
// Forward the original URI; Application.onCreate has no launch intent.
// The app validates the link and checks permission in mayMeasureLink.
intent?.data?.takeIf { mayMeasureLink(it) }?.let { TrackHub.handleDeepLink(applicationContext, it) }
val openAiConsent = TrackHubOpenAiAdsConsent(
    measurement = measurementDecision,
    userData = userDataDecision,
    personalization = personalizationDecision,
)
TrackHub.start(applicationContext, TrackHubConfig(
    sdkKey = trackHubSdkKey,
    collectAdvertisingId = false,
    googleAdsConsent = savedGoogleConsent,
    openAiAdsConsent = openAiConsent,
))
// Call after a real CMP change, including withdrawal/unknown:
TrackHub.updateOpenAiAdsConsent(updatedOpenAiConsent)
```

Each decision is `TrackHubConsentStatus.GRANTED`, `DENIED` or `UNKNOWN`.
Unknown measurement is not permission to send. User-data and personalization
decisions are independent; they never inherit Google consent or advertising-ID
availability. Full snapshots carry an increasing revision, and erasure clears
local values. The Google consent/identifier behavior is unchanged.

Requires platform migration `0089_openai_destination_consent` and its delivery
policy release before enabling ChatGPT Ads. That server release can recover a
signed late Play referrer at the immutable original installation time (within
the provider event window); a warm app link cannot manufacture an installation.
Test a real Play install and CMP withdrawal. Build success or API acceptance is
not proof of attribution in Ads reporting. Never put a CAPI key in the app.

## APIs introduced in Android 3.0.7 (included in 3.0.9)

These shared APIs are also available on iOS. Keep the current `3.0.9`
dependency from the installation instructions above; this section documents
when the APIs were introduced, not a separate version to install.

```kotlin
TrackHub.trackOnboardingShown(deduplicationId = "onboarding-v1")
TrackHub.trackPaywallShown(TrackHubSalesPlacement.ONBOARDING)
TrackHub.trackPurchaseCtaTapped(TrackHubSalesPlacement.IN_APP)
TrackHub.setGoogleClickIds(gclid = capturedGclid)
```

The sales helpers use `ob_shown`, `pw_shown`, and `purchase_cta_tapped`.
They accept callback/partner parameters and optional deduplication IDs. Like
iOS, onboarding removes `placement_name`; paywall/purchase intent always uses
the typed placement. These are non-financial events, not confirmed purchases.
`setGoogleClickIds` accepts optional `gclid`, `gbraid`, and `wbraid`, preserves
case, and passes them once with the forced session. Prefer `handleDeepLink`
when the incoming URI is available, especially for OpenAI `oppref`.

An optional `TrackHubConfig.deliveryFailureHandler` receives
`TrackHubDeliveryFailure.CredentialsRejected(path)` on the main thread once
per process after a final HTTP 401. A recoverable clock-skew response retries
first without notifying the host. The callback includes no key, token, user
identifier, or response body. Measurement stops until the next process;
`gdprForgetMe` remains available. Host callback failures remain host-owned.

For a ChatGPT Ads acquisition, use the app's TrackHub measurement link as the
ad destination. The updated platform redirect carries the raw `oppref` into
Google Play's `referrer`; the SDK already forwards Install Referrer in the
signed install report. Forward warm/cold app links using
`TrackHub.handleDeepLink(context, uri)` too. Link exactly one ChatGPT Ads
connection with its Pixel ID and server-only CAPI key. Trials and purchases
need the configured billing source and explicit provider identity binding.
Verify a real Play installation before treating attribution as live.

Firebase can stay installed. Choose Hybrid in TrackHub if Firebase should
supply product events while TrackHub owns installs/sessions/attribution;
avoid reporting the same product event from both sources. Apple ATT,
SKAdNetwork/AdAttributionKit and iOS ODM are platform-specific and are not
Android APIs. Android uses Play Install Referrer and its existing remote
advertising-ID collection setting.

## SDK 3 identity and billing

SDK 3 uses its durable `install_uid` as the internal measurement `user_id`.
Billing identities are optional provider-scoped bindings and never rename the
installation.

Version 3.0.3 synchronously commits a newly generated `install_uid` before any
report may use it. Commit failure opens the process-local storage circuit, so a
hard kill cannot turn an acknowledged installation into a second identity on
the next launch.

Version 3.0.6 applies the same synchronous boundary to `first_open_at_ms`,
including migration of the existing 3.0.0–3.0.5 preference. A hard kill after
delivery can no longer regenerate Google's `first_open_at`. Commit failure
opens the same process-local storage circuit and stops measurement without
blocking or crashing the host application; the next launch retries.

```kotlin
TrackHub.start(applicationContext, TrackHubConfig(
    sdkKey = trackHubSdkKey,
    collectAdvertisingId = false,
    googleAdsConsent = savedGoogleConsent,
))
TrackHub.setExternalIdentity("apphud", Apphud.userId())
// or
TrackHub.setExternalIdentity("revenuecat", Purchases.sharedInstance.appUserID)
```

The host owns all billing imports and calls. TrackHub contains no Apphud /
RevenueCat dependency, reflection or version probing. A provider logout is
`setExternalIdentity(provider, null)` and affects no other provider.
The desired identity is persisted immediately, but production delivery waits
for the install acknowledgement. Test Lab remains independent. Version 3.0.1
also lets a queued production install pass a blocked 3.0.0 identity head.

## Android identifiers

Version 3.0.9 can read App Set ID when the advertising ID is unavailable.
This legacy behavior requires a review before enabling collection. Leave
collection disabled for advertising integrations on affected versions.
Use `collectAdvertisingId = false` in the host and keep the owner switch off.
Check the actual installed version before enabling any permitted collection.

The [Google Play User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311)
restricts App Set ID to essential non-advertising purposes. Never use it to
measure or personalize ads, replace a missing advertising ID in an ad request
or link people and devices. Disclose permitted collection and use to users.
A permission in the manifest or a setting in the dashboard cannot establish consent.

## Server-owned measurement geography (3.0.3)

The SDK does not learn or cache the server's geography result. On every
official SDK request Daively resolves current geography from a trusted edge
country header or its local country-only GeoIP database. Only when those are
unavailable does the server use the optional host `countryCode`, followed by
the stored installation country for later reports. Manual S2S requests skip
request-IP GeoIP so a backend location cannot become the user's country.

The SDK never uses Locale or GPS as geography and never discovers, stores or
sends an IP address. Host EEA/consent signals remain request inputs, but
destination policy is enforced on the server. The install response may contain
the integer `geo_ack_version: 1` compatibility marker for already-published
3.0.2 clients; it never contains `country` or `eea`, and 3.0.3 ignores it.

When upgrading from 3.0.2, the SDK deletes the retired install-scoped geography
cache and removes any queued `install_geo_refresh` report before delivery.

## Consent defaults

Check the link scheme, host, route and parameters before measurement. Keep
contact details, tokens and credentials out of campaign URLs and logs. Use
test links in an isolated destination for validation.

The host app supplies the consent UI. Record the user's decision and give
them a way to withdraw it. Treat `adUserData` and `adPersonalization` as
separate choices. Device permissions and identifier availability cannot
establish consent. Configure Firebase separately if it is used.

Read the saved decision for each purpose
before startup and pass the complete snapshot as `googleAdsConsent`. Use `granted`
only for an affirmative choice, `denied` for refusal or withdrawal and `unknown` if
there is no recorded decision. Omitting a field can reset that choice to unknown.
If required permission is missing, wait before the affected processing, including
handling campaign links. Defer startup if those operations cannot be isolated.

Missing values can permit sharing. The December 2026 server release defaults missing
Google fields to denied for confirmed EEA, UK and Swiss traffic unless overridden.
For other or unknown locations they can resolve to granted. Explicit refusals
take precedence in consent metadata. Destination filters determine which data
can still leave the server. Check the effective settings and actual outbound
fields in a test destination. See [Google's EU user consent policy](https://www.google.com/about/company/user-consent-policy/)
and [Firebase consent mode](https://developers.google.com/tag-platform/security/guides/app-consent).

Persist a change first, immediately stop affected app operations and send the
latest full snapshot with `updateGoogleAdsConsent`. Recheck the saved decision
after startup and on relaunch. Do not assume a pending update has been applied
or that an in-process retry can recover a failed initialization.

Track an erasure request until confirmed. Invalidate pending work and ignore
late responses from an older privacy state. Keep measurement stopped if
listener cleanup or deletion fails. Confirm storage and server
state after an offline relaunch. For React Native, also check the wrapper's
startup queue and URL listener cleanup.

In Android 3.0.9 the owner switch and host collection setting govern
identifier collection. A consent value by itself does not disable collection.
Keep the owner switch off or use `collectAdvertisingId = false` when collection
is not permitted. Android 3.0.10 also requires an explicit user-data grant for
GAID and removes App Set ID. Test the actual binary used by the host.

Public measurement, deep-link, consent, attribution, push-token, purchase
context and erasure methods remain asynchronous. Sessions coalesce for 30
minutes in background; a captured `gclid`, `gbraid`, or `wbraid` deep link can
force a new session and is cleared only after that session is durably queued.

## Optional engagement-event deduplication

```kotlin
TrackHub.trackEvent("tutorial_done", deduplicationId = "tutorial-v1")
```

Blank keys behave as absent, while nonblank keys over 256 UTF-8 bytes skip the
event. iOS and Android derive `client_event_id` as `dedup1-` plus lowercase
SHA-256 of
`install_uid + NUL + event_name + NUL + trimmed_deduplication_id`. The scope is
one installation and event name: a repeated host call on that installation is
idempotent, while another installation cannot be suppressed. Omitting the key
keeps the existing random event ID behavior. Shared fixture:

```text
install_uid: 11111111-2222-4333-8444-555555555555
event_name: tutorial_done
deduplication_id: order-42
client_event_id: dedup1-9068017e11119b7a3c99163c1cb825e87ecda0542a4405cb526d506b941eb579
```

Deduplication lasts for the measurement-event retention window: 90 days by
default, configurable at account level, and indefinite when retention is `0`.

Money rules match the server contract: provider-only revenue is allowed, store
verification is an optional trust upgrade, transaction-family ownership beats
device activity, and explicit Family Sharing does not count or forward.

Release verification:

1. Confirm dependency resolution contains no billing SDK through TrackHub.
2. Run a clean Test Lab install and verify install precedes session.
3. Exercise provider anonymous ID, login, logout and restore.
4. Verify Apphud 3.6.2 (QR Scanner canary) compiles without TrackHub conflicts.
5. Test 29:59/30:01 session boundaries and forced deep-link session.
6. Test a sandbox purchase plus authenticated provider webhook.
7. Test airplane mode, process death and exactly-once queue drain.
8. Test offline `gdprForgetMe` and relaunch.
9. Confirm SDK Key, install credential and external IDs are absent from logs.

SDK 3 is a clean break made before commercial integrations. Native SDK 2.x
reports are intentionally rejected rather than maintained as a second contract.
