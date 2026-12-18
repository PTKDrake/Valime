# Legacy Hugging Face Space deployment (inactive)

The active private bucket is `hf://buckets/valime/valime-diagnostics`. Do not place its
write token in the Android app.

The Cloudflare Workers gateway in `infrastructure/diagnostics-gateway` replaces this deployment path.
Keep this document only as a rollback reference; do not deploy it unless that gateway is unavailable.

On July 30, 2026, Hugging Face rejected both `zero-a10g` and `cpu-basic` creation for the tested account
with HTTP 402. The token has `repo.write`, and the account is older than 30 days, so this is an
account-level compute entitlement restriction rather than an authentication problem. Keep the
Android endpoint disabled until Hugging Face grants free compute eligibility or a community grant.

After Hugging Face confirms eligibility and `hf auth whoami` prints `valime`, retry the
free-compatible runtime:

```powershell
hf repos create valime/valime-diagnostics `
  --type space `
  --space-sdk gradio `
  --public `
  --flavor zero-a10g `
  -v hf://buckets/valime/valime-diagnostics:/data
```

The receiver never imports `spaces` and never uses `@spaces.GPU`, so diagnostic requests remain in
the ordinary CPU process and should not consume ZeroGPU execution minutes.

Upload only the receiver directory to the Space:

```powershell
hf upload valime/valime-diagnostics infrastructure/diagnostics-space . --repo-type space
```

Wait for `https://HF_USER-valime-diagnostics.hf.space/health` to return `{"status":"ok"}`. Then
build the Android app with the endpoint enabled:

```powershell
./gradlew assembleRelease `
  -PdiagnosticsUploadUrl=https://HF_USER-valime-diagnostics.hf.space
```

Never enable the Android endpoint before the health check succeeds. Never select `cpu-upgrade`,
paid storage, persistent Space disk, or any paid GPU flavor.
