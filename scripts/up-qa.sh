#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
ACC_ID=$(aws sts get-caller-identity --query Account --output text)
REG="${ACC_ID}.dkr.ecr.us-east-1.amazonaws.com"

echo "=== [1/5] Actualizando repo y levantando qa-compute (Account $ACC_ID) ==="
cd "$REPO_ROOT"
git pull origin qa || true
cd "$REPO_ROOT/infra/envs/qa-compute"
terraform init -input=false
terraform apply -auto-approve
API_URL=$(terraform output -raw api_gateway_url)

echo "=== [2/5] Conectando kubectl a nyxos-qa-eks ==="
aws eks update-kubeconfig --region us-east-1 --name nyxos-qa-eks

echo "=== [3/5] Sincronizando Secrets desde AWS Secrets Manager ==="
RDS_JSON=$(aws secretsmanager get-secret-value --secret-id nyxos-qa/rds/postgres --query SecretString --output text)
AD_JSON=$(aws secretsmanager get-secret-value --secret-id nyxos-qa/ad/admin --query SecretString --output text)

RDS_HOST=$(echo "$RDS_JSON" | jq -r '.host')
RDS_PORT=$(echo "$RDS_JSON" | jq -r '.port')
RDS_DB=$(echo "$RDS_JSON" | jq -r '.dbname')
RDS_USER=$(echo "$RDS_JSON" | jq -r '.username')
RDS_PASS=$(echo "$RDS_JSON" | jq -r '.password')
AD_LDAPS=$(echo "$AD_JSON" | jq -r '.ldaps_url')
AD_BASE=$(echo "$AD_JSON" | jq -r '.base_dn')
AD_BIND=$(echo "$AD_JSON" | jq -r '.bind_dn')
AD_PASS=$(echo "$AD_JSON" | jq -r '.password')

kubectl create secret generic identity-secrets -n nyxos-core \
  --from-literal=RDS_HOST="$RDS_HOST" --from-literal=RDS_PORT="$RDS_PORT" \
  --from-literal=RDS_DB="$RDS_DB" --from-literal=RDS_USERNAME="$RDS_USER" \
  --from-literal=RDS_PASSWORD="$RDS_PASS" --from-literal=AD_LDAPS_URL="$AD_LDAPS" \
  --from-literal=AD_BASE_DN="$AD_BASE" --from-literal=AD_BIND_DN="$AD_BIND" \
  --from-literal=AD_BIND_PASSWORD="$AD_PASS" --from-literal=AD_TRUST_ALL_CERTS="true" \
  --dry-run=client -o yaml | kubectl apply -f -

kubectl create secret generic ticketing-secrets -n nyxos-core \
  --from-literal=RDS_HOST="$RDS_HOST" --from-literal=RDS_PORT="$RDS_PORT" \
  --from-literal=RDS_DB="$RDS_DB" --from-literal=RDS_USERNAME="$RDS_USER" \
  --from-literal=RDS_PASSWORD="$RDS_PASS" --from-literal=DYNAMODB_TICKETS_TABLE="nyxos-qa-tickets-read" \
  --from-literal=AWS_REGION="us-east-1" \
  --dry-run=client -o yaml | kubectl apply -f -

echo "=== [4/5] Desplegando microservicios con el ultimo tag disponible en ECR ==="
TAG="${IMAGE_TAG:-$(aws ecr describe-images --repository-name nyxos/identity-service --query 'sort_by(imageDetails,& imagePushedAt)[-1].imageTags[0]' --output text)}"
echo "Usando TAG=$TAG"

cd "$REPO_ROOT"
helm upgrade --install discovery-service ./deploy/helm/spring-service -n nyxos-core \
  --set image.repository="$REG/nyxos/discovery-service" --set image.tag="$TAG" \
  --set service.port=8761 --set service.targetPort=8761 --wait --timeout 4m

helm upgrade --install identity-service ./deploy/helm/spring-service -n nyxos-core \
  --set image.repository="$REG/nyxos/identity-service" --set image.tag="$TAG" \
  --set envFromSecret="identity-secrets" --wait --timeout 4m

helm upgrade --install ticketing-service ./deploy/helm/spring-service -n nyxos-core \
  --set image.repository="$REG/nyxos/ticketing-service" --set image.tag="$TAG" \
  --set envFromSecret="ticketing-secrets" --wait --timeout 4m

if [ -n "${SMTP_APP_PASSWORD:-}" ]; then
  echo "=== [5/5] Configurando n8n automaticamente ==="
  bash "$SCRIPT_DIR/bootstrap-n8n.sh"
else
  echo "=== [5/5] Omitiendo n8n (pasa SMTP_APP_PASSWORD para configurarlo automaticamente) ==="
fi

echo "=========================================="
echo "QA 100% LISTO EN: $API_URL"
kubectl get pods -n nyxos-core
echo "=========================================="