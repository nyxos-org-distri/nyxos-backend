#!/usr/bin/env bash
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR/../infra/envs/qa-compute"
echo "=== Destruyendo qa-compute (qa-foundation queda intacta a $0/hora) ==="
terraform destroy -auto-approve
echo "=== LISTO: Ya puedes presionar End Lab en AWS Academy sin quemar creditos ==="