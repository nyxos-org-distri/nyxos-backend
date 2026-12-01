output "vpc_id" {
  value = aws_vpc.main.id
}

output "public_subnet_ids" {
  value = aws_subnet.public[*].id
}

output "data_subnet_ids" {
  value = aws_subnet.private_data[*].id
}

output "eks_cluster_name" {
  value = aws_eks_cluster.main.name
}

output "eks_cluster_endpoint" {
  value = aws_eks_cluster.main.endpoint
}

output "ecr_repository_urls" {
  value = { for k, v in aws_ecr_repository.repos : k => v.repository_url }
}

output "rds_endpoint" {
  value = aws_db_instance.shared_postgres.address
}

output "dynamodb_tickets_table" {
  value = aws_dynamodb_table.tickets_read.name
}

output "bastion_public_ip" {
  value = aws_instance.bastion.public_ip
}

output "ad_private_ip" {
  value = aws_instance.samba_ad.private_ip
}
output "kafka_bootstrap_server" {
  value = "kafka.nyxos-messaging.svc.cluster.local:9092"
}

output "rabbitmq_host" {
  value = "rabbitmq.nyxos-messaging.svc.cluster.local"
}
output "api_gateway_url" {
  value = aws_apigatewayv2_api.nyxos.api_endpoint
}