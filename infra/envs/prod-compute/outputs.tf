output "api_gateway_url" {
  description = "Persistent HTTPS URL from foundation layer"
  value       = local.api_gateway_url
}

output "load_balancer_dns" {
  description = "Dynamic DNS hostname of the NGINX Ingress AWS Load Balancer"
  value       = local.nginx_lb_hostname
}

output "eks_cluster_name" {
  description = "Amazon EKS cluster name"
  value       = aws_eks_cluster.main.name
}

output "eks_autoscaling_group_name" {
  description = "Underlying AWS Auto Scaling Group name for EKS Spot worker nodes"
  value       = aws_eks_node_group.spot_nodes.resources[0].autoscaling_groups[0].name
}

output "bastion_public_ip" {
  description = "Public IP of the Bastion Host in the public subnet"
  value       = aws_instance.bastion.public_ip
}

output "ad_private_ip" {
  description = "Private IP of Samba Active Directory (no public IP)"
  value       = aws_instance.samba_ad.private_ip
}

output "bastion_proxyjump_command" {
  description = "Ready-to-run SSH ProxyJump command into the private Samba AD instance"
  value       = "ssh -i labsuser.pem -J ec2-user@${aws_instance.bastion.public_ip} ubuntu@${aws_instance.samba_ad.private_ip}"
}

output "rds_endpoint" {
  description = "Private RDS PostgreSQL endpoint"
  value       = aws_db_instance.shared_postgres.address
}

output "dynamodb_tickets_table" {
  description = "DynamoDB CQRS read table from foundation layer"
  value       = local.dynamodb_tickets_table
}

output "artifacts_bucket_name" {
  description = "S3 release artifacts bucket from foundation layer"
  value       = local.artifacts_bucket_name
}

output "kafka_bootstrap_server" {
  value = "kafka.nyxos-messaging.svc.cluster.local:9092"
}

output "rabbitmq_host" {
  value = "rabbitmq.nyxos-messaging.svc.cluster.local"
}