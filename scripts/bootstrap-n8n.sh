#!/usr/bin/env bash
set -euo pipefail

SMTP_USER="${SMTP_USER:-dadiaz1h@gmail.com}"
SMTP_APP_PASSWORD="${SMTP_APP_PASSWORD:-}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

if [ -z "$SMTP_APP_PASSWORD" ]; then
  echo "ERROR: Exporta tu Contraseña de Aplicacion de Gmail antes de correr este script:"
  echo "  export SMTP_APP_PASSWORD='tu_clave_de_16_letras'"
  exit 1
fi

echo "=== Esperando pod de n8n en namespace automation ==="
kubectl rollout status deployment/n8n -n automation --timeout=3m
N8N_POD=$(kubectl get pods -n automation -l app=n8n -o jsonpath='{.items[0].metadata.name}')
echo "Pod detectado: $N8N_POD"

TMP_CREDS=$(mktemp)
trap 'rm -f "$TMP_CREDS"' EXIT

cat > "$TMP_CREDS" <<EOF
[
  {
    "id": "nyxos-kafka-cred",
    "name": "NyxOS Kafka",
    "type": "kafka",
    "data": {
      "clientId": "n8n-nyxos",
      "brokers": "kafka.nyxos-messaging.svc.cluster.local:9092",
      "ssl": false,
      "authentication": false
    }
  },
  {
    "id": "nyxos-smtp-cred",
    "name": "NyxOS Gmail SMTP",
    "type": "smtp",
    "data": {
      "user": "${SMTP_USER}",
      "password": "${SMTP_APP_PASSWORD}",
      "host": "smtp.gmail.com",
      "port": 465,
      "secure": true
    }
  }
]
EOF

kubectl exec -n automation "$N8N_POD" -- sh -c "rm -rf /tmp/nyxos-workflows && mkdir -p /tmp/nyxos-workflows"
kubectl cp "$TMP_CREDS" "automation/${N8N_POD}:/tmp/nyxos-creds.json"
for wf in "$REPO_ROOT"/automation/n8n/workflows/*.json; do
  kubectl cp "$wf" "automation/${N8N_POD}:/tmp/nyxos-workflows/$(basename "$wf")"
done

echo "=== Importando credenciales y workflows en n8n ==="
kubectl exec -n automation "$N8N_POD" -- n8n import:credentials --input=/tmp/nyxos-creds.json
kubectl exec -n automation "$N8N_POD" -- n8n import:workflow --separate --input=/tmp/nyxos-workflows

echo "=== Activando workflows y reiniciando n8n para enganchar Kafka Triggers ==="
kubectl exec -n automation "$N8N_POD" -- n8n update:workflow --id=nyxoswf000000001 --active=true
kubectl exec -n automation "$N8N_POD" -- n8n update:workflow --id=nyxoswf000000002 --active=true
kubectl exec -n automation "$N8N_POD" -- n8n update:workflow --id=nyxoswf000000003 --active=true
kubectl exec -n automation "$N8N_POD" -- rm -f /tmp/nyxos-creds.json

kubectl rollout restart deployment/n8n -n automation
kubectl rollout status deployment/n8n -n automation --timeout=3m
echo "=== LISTO: n8n esta escuchando Kafka y enviando correos desde ${SMTP_USER} ==="