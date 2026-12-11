output "account_id" {
  description = "AWS Account ID hosting the foundation layer"
  value       = local.account_id
}

output "vpc_id" {
  description = "Persistent VPC ID"
  value       = aws_vpc.main.id
}

output "vpc_cidr" {
  description = "Persistent VPC CIDR block"
  value       = aws_vpc.main.cidr_block
}

output "public_subnet_ids" {
  description = "Public subnet IDs for Bastion, Load Balancers, and EKS nodes"
  value       = aws_subnet.public[*].id
}

output "private_data_subnet_ids" {
  description = "Private subnet IDs with no public IPs for RDS PostgreSQL and Samba AD"
  value       = aws_subnet.private_data[*].id
}

output "api_gateway_id" {
  description = "Persistent API Gateway v2 ID consumed by the compute layer"
  value       = aws_apigatewayv2_api.nyxos.id
}

output "api_gateway_url" {
  description = "Stable public HTTPS endpoint for NyxOS"
  value       = aws_apigatewayv2_api.nyxos.api_endpoint
}

output "ecr_repository_urls" {
  description = "Map of service names to immutable ECR repository URLs"
  value       = { for k, v in aws_ecr_repository.repos : k => v.repository_url }
}

output "artifacts_bucket_name" {
  description = "S3 bucket storing versioned web, mobile, and desktop release artifacts"
  value       = terraform_data.artifacts_bucket.output
}

output "dynamodb_tickets_table" {
  description = "DynamoDB CQRS read model table name"
  value       = aws_dynamodb_table.tickets_read.name
}
output "custom_domain_name" {
  description = "Custom DNS domain name configured for this environment"
  value       = var.custom_domain_name
}

output "custom_domain_acm_validation_cnames" {
  description = "Step 1 CNAME record(s) to give the instructor for ACM TLS validation"
  value = var.custom_domain_name != "" ? [
    for dvo in aws_acm_certificate.custom_domain[0].domain_validation_options : {
      record_name  = dvo.resource_record_name
      record_type  = dvo.resource_record_type
      record_value = dvo.resource_record_value
    }
  ] : []
}

output "custom_domain_target_cname" {
  description = "Step 2 CNAME target for instructor DNS (point custom_domain_name -> this value)"
  value       = var.custom_domain_name != "" && var.custom_domain_cert_validated ? aws_apigatewayv2_domain_name.custom[0].domain_name_configuration[0].target_domain_name : ""
}
