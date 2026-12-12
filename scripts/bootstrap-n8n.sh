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

echo "=== [1/4] Verificando deployment n8n en namespace automation ==="
kubectl rollout status deployment/n8n -n automation --timeout=3m
N8N_IMAGE=$(kubectl get deployment n8n -n automation -o jsonpath='{.spec.template.spec.containers[0].image}')
echo "Usando imagen: $N8N_IMAGE"

TMP_CREDS=$(mktemp)
trap 'rm -f "$TMP_CREDS"; kubectl delete secret n8n-bootstrap-creds -n automation --ignore-not-found >/dev/null 2>&1 || true' EXIT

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

echo "=== [2/4] Cargando ConfigMap de workflows y Secret temporal ==="
kubectl create configmap n8n-workflows-cm -n automation \
  --from-file="$REPO_ROOT/automation/n8n/workflows" \
  --dry-run=client -o yaml | kubectl apply -f -

kubectl create secret generic n8n-bootstrap-creds -n automation \
  --from-file=nyxos-creds.json="$TMP_CREDS" \
  --dry-run=client -o yaml | kubectl apply -f -

echo "=== [3/4] Ejecutando Kubernetes Job para importar en RDS (sin kubectl exec) ==="
kubectl delete job n8n-bootstrap -n automation --ignore-not-found

cat <<EOF | kubectl apply -f -
apiVersion: batch/v1
kind: Job
metadata:
  name: n8n-bootstrap
  namespace: automation
spec:
  backoffLimit: 1
  ttlSecondsAfterFinished: 60
  template:
    spec:
      restartPolicy: Never
      containers:
        - name: n8n-bootstrap
          image: ${N8N_IMAGE}
          command:
            - /bin/sh
            - -c
            - |
              set -e
              n8n import:credentials --input=/creds/nyxos-creds.json
              for f in /workflows/*.json; do
                n8n import:workflow --input="\$f"
              done
              n8n update:workflow --id=nyxoswf000000001 --active=true
              n8n update:workflow --id=nyxoswf000000002 --active=true
              n8n update:workflow --id=nyxoswf000000003 --active=true
          envFrom:
            - secretRef:
                name: n8n-secrets
          env:
            - name: DB_TYPE
              value: "postgresdb"
            - name: DB_POSTGRESDB_SSL_ENABLED
              value: "true"
            - name: DB_POSTGRESDB_SSL_REJECT_UNAUTHORIZED
              value: "false"
            - name: N8N_ENFORCE_SETTINGS_FILE_PERMISSIONS
              value: "true"
            - name: DB_TABLE_PREFIX
              value: "n8n_"
            - name: GENERIC_TIMEZONE
              value: "America/Guayaquil"
          volumeMounts:
            - name: creds
              mountPath: /creds
              readOnly: true
            - name: workflows
              mountPath: /workflows
              readOnly: true
      volumes:
        - name: creds
          secret:
            secretName: n8n-bootstrap-creds
        - name: workflows
          configMap:
            name: n8n-workflows-cm
EOF

kubectl wait --for=condition=complete job/n8n-bootstrap -n automation --timeout=3m

echo "=== [4/4] Reiniciando n8n para enganchar los Kafka Triggers ==="
kubectl rollout restart deployment/n8n -n automation
kubectl rollout status deployment/n8n -n automation --timeout=3m
echo "=== LISTO: n8n importo los 3 workflows y esta enviando correos desde ${SMTP_USER} ==="