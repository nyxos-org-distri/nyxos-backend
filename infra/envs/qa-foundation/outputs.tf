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
  value       = aws_s3_bucket.artifacts.bucket
}

output "dynamodb_tickets_table" {
  description = "DynamoDB CQRS read model table name"
  value       = aws_dynamodb_table.tickets_read.name
}