# Deploying the demo to Google Cloud Run

The public demo shares its Google Cloud project and its database with the
[G-Commerce API](https://github.com/gussttaav/g-commerce-springboot-api), whose
[guide](https://github.com/gussttaav/g-commerce-springboot-api/blob/main/docs/CLOUD_RUN.md) creates both: the TiDB Cloud
database, the `mysql-password` secret, the `dockerhub` repository of Artifact Registry and the `github` identity pool.
Follow it first; this one only adds what this application needs.

- The tables of both applications are the same, so a purchase made in one appears in the other. **Don't run
  `mysql-init/shopping_db.sql` there: it deletes the database.**
- The API's `reset-demo-data` job restores the demo data of both every day at 03:00 UTC.
- The demo accounts are shared too, so `DEMO_PROTECTED_ACCOUNTS` must list them here as well. Otherwise a visitor could
  change their passwords and lock everybody out of both demos.
- The `cloud` profile connects to MySQL over TLS, trusts the proxy's headers and only logs to the console.
- Sessions are kept in memory, so the service runs a single instance, and visitors have to sign in again after it stops
  for lack of use or is updated. The cart is kept in the browser.

## 1. The service

```bash
export PROJECT_ID=<project> REGION=europe-west1 MYSQL_HOST=<host>:4000 MYSQL_USER=<prefix>.app
gcloud config set project "$PROJECT_ID"
gcloud config set run/region "$REGION"

gcloud iam service-accounts create g-commerce-thymeleaf-app
export APP_SA="g-commerce-thymeleaf-app@$PROJECT_ID.iam.gserviceaccount.com"
gcloud secrets add-iam-policy-binding mysql-password \
  --member "serviceAccount:$APP_SA" --role roles/secretmanager.secretAccessor

# "^;^" makes ";" the separator, because the list of accounts contains a comma
gcloud run deploy g-commerce-thymeleaf --service-account "$APP_SA" \
  --image "$REGION-docker.pkg.dev/$PROJECT_ID/dockerhub/<docker-hub-user>/g-commerce-thymeleaf:latest" \
  --set-env-vars "^;^SPRING_PROFILES_ACTIVE=cloud;MYSQL_HOST=$MYSQL_HOST;MYSQL_USER=$MYSQL_USER;DEMO_PROTECTED_ACCOUNTS=admin@example.com,john@example.com;JAVA_TOOL_OPTIONS=-XX:TieredStopAtLevel=1" \
  --set-secrets MYSQL_PASSWORD=mysql-password:latest \
  --cpu 1 --memory 1Gi --cpu-boost --min-instances 0 --max-instances 1 --allow-unauthenticated
```

## 2. Automatic deployment

This repository gets its own identity provider and service account, which can only update this service.

```bash
export REPO=<owner>/g-commerce-thymeleaf
export REPO_ID=$(gh api "repos/$REPO" --jq .id)
gcloud iam service-accounts create g-commerce-thymeleaf-deploy
export DEPLOY_SA="g-commerce-thymeleaf-deploy@$PROJECT_ID.iam.gserviceaccount.com"

gcloud run services add-iam-policy-binding g-commerce-thymeleaf \
  --member "serviceAccount:$DEPLOY_SA" --role roles/run.developer
gcloud artifacts repositories add-iam-policy-binding dockerhub --location "$REGION" \
  --member "serviceAccount:$DEPLOY_SA" --role roles/artifactregistry.reader
gcloud iam service-accounts add-iam-policy-binding "$APP_SA" \
  --member "serviceAccount:$DEPLOY_SA" --role roles/iam.serviceAccountUser

gcloud iam workload-identity-pools providers create-oidc g-commerce-thymeleaf --location global \
  --workload-identity-pool github --issuer-uri https://token.actions.githubusercontent.com \
  --attribute-mapping 'google.subject=assertion.sub,attribute.repository=assertion.repository' \
  --attribute-condition "assertion.repository == '$REPO' && assertion.repository_id == '$REPO_ID' && assertion.ref == 'refs/heads/main'"
export POOL=$(gcloud iam workload-identity-pools describe github --location global --format 'value(name)')
gcloud iam service-accounts add-iam-policy-binding "$DEPLOY_SA" --role roles/iam.workloadIdentityUser \
  --member "principalSet://iam.googleapis.com/$POOL/attribute.repository/$REPO"

gh variable set GCP_REGION --repo "$REPO" --body "$REGION"
gh variable set GCP_DEPLOY_SERVICE_ACCOUNT --repo "$REPO" --body "$DEPLOY_SA"
gh variable set GCP_WORKLOAD_IDENTITY_PROVIDER --repo "$REPO" --body "$POOL/providers/g-commerce-thymeleaf"
# The last one turns the deployments on
gh variable set GCP_PROJECT_ID --repo "$REPO" --body "$PROJECT_ID"
```

From then on, `cloud-run-deploy.yml` deploys the image of each push to `main` that passes the checks.
