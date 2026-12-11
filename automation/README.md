# NyxOS Automation (`nyxos-automation`)

Version-controlled n8n workflows deployed to Amazon EKS (`automation` namespace) and connected to Apache Kafka (`kafka.nyxos-messaging.svc.cluster.local:9092`) via **Kafka Trigger** (zero REST calls from microservices to n8n).

## Workflows (First Deliverable)
| Workflow | Trigger / Topic | Consumer Group | Purpose |
| :--- | :--- | :--- | :--- |
| `wf-identity-welcome` | `identity.user-registered.v1` | `n8n-wf-identity-welcome` | Welcome message and CRM sync for new guests |
| `wf-identity-security-alert` | `identity.login-failed-repeatedly.v1` | `n8n-wf-identity-security-alert` | High-severity security alert on repeated login failures |
| `wf-ticketing-qr-delivery` | `ticketing.ticket-issued.v1` | `n8n-wf-ticketing-qr-delivery` | Dispatch signed QR ticket to guest |
| `wf-error-handler` | `Error Trigger` | N/A | Global error handler / dead-letter notification |