# Release Readiness Checklist

Run this quick checklist before a release demo or stakeholder walkthrough.

## Pre-Release Environment Check

- [ ] Backend is running at `http://localhost:8080` **or** [https://v-beta-api-6vqd6rspuq-ue.a.run.app](https://v-beta-api-6vqd6rspuq-ue.a.run.app) for hosted staging
- [ ] Frontend is running at `http://localhost:3000` **or** [https://v-beta-mncoop.vercel.app/](https://v-beta-mncoop.vercel.app/) for hosted staging
- [ ] Cloud SQL proxy is running (if required for **local** environment)
- [ ] Neon schema is applied (if this is hosted staging; see [deployment.md](../setup/deployment.md))
- [ ] Firebase/GCP credentials are valid for release environment
- [ ] Browser cache/session is clean or intentionally prepared

## Critical Flow Checks (Must Pass)

- [ ] App landing page loads without console-breaking errors
- [ ] Email/password login works
- [ ] Google login works (if enabled for release environment)
- [ ] Main page loads wall sections
- [ ] Wall section opens and problems display
- [ ] Problem detail page opens
- [ ] Comment can be posted by authenticated user
- [ ] Solution beta upload flow works (or known fallback explained)
- [ ] Account page loads current account info
- [ ] Admin account role change works (if admin flow is in release scope)

## Role-Specific Checks

- [ ] Guest can browse but cannot perform authenticated actions
- [ ] Setter role sees problem-management controls
- [ ] Admin role sees account-management and wall-section admin controls

## API/Health Checks

- [ ] `GET /api/health` returns healthy response
- [ ] `GET /api/v1/meta` returns app metadata
- [ ] Error responses use the shared JSON envelope (API-02 through API-08)
- [ ] Frontend error messages show readable text, not raw JSON
- [ ] Backend error envelope and frontend parser are in the same release

## Release Readiness

- [ ] Known limitations list is ready to explain
- [ ] Backup validation path prepared (in case upload/cloud dependency fails)
- [ ] Test accounts are available and credentials verified
- [ ] Presenter has role-switching plan for showing permission differences

## Sign-Off

- **Date:**
- **Tester:**
- **Result:** Pass / Fail / Conditional
- **Notes:**
