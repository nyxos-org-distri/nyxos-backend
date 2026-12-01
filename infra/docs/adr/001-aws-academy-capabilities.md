# ADR-001: AWS Academy Learner Lab Capability Check (QA Account)

## Context
Before provisioning infrastructure for NyxOS QA (Account ID: 496534461995, Region: us-east-1), a read-only capability check was executed.

## Findings
- **Available:** STS, LabRole (IAM), EKS, ECR, Directory Service (AD), DynamoDB, RDS (PostgreSQL), API Gateway v2, Secrets Manager.
- **Restricted:** Amazon SES.

## Decisions
1. Reuse pre-existing `LabRole` (`account_mode = "academy"`).
2. Apply Lean Mode in QA: Multi-AZ VPC without NAT Gateway, EKS Spot nodes (`t3.medium`, scalable to 0), in-cluster Kafka/RabbitMQ, and single small RDS PostgreSQL instance.
3. **Plan B for SES:** n8n workflows will send notifications via external SMTP / webhook instead of Amazon SES.
