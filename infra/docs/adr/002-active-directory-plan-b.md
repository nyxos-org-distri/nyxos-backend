# ADR-002: Active Directory Plan B (Samba AD DC on EC2)

## Context
During QA provisioning (`SCRUM-16`), AWS Directory Service rejected `SimpleAD` creation (`Simple AD is no longer open to new customers`). AWS Managed Microsoft AD Standard Edition exceeds the Lean Mode budget for AWS Academy Learner Lab and requires additional CA setup to enable LDAPS.

## Decision
Activate Plan B defined in the NyxOS Architecture Report and AI Guide: deploy a **Samba Active Directory Domain Controller** (`corp.nyxos.local`) on an EC2 `t3.small` instance provisioned via Terraform, exposing LDAPS (port 636) strictly inside the VPC CIDR (`10.10.0.0/16`) with credentials stored in AWS Secrets Manager (`nyxos-qa/ad/admin`).

## Consequences
- Preserves 100% of the Active Directory LDAP/LDAPS contract (`DC=corp,DC=nyxos,DC=local`, `memberOf`, `sAMAccountName`) and the Anti-Corruption Layer in `identity-service`.
- Cuts AD infrastructure cost in QA by over 80% while remaining fully reproducible from Terraform.