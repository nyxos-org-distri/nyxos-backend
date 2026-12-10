variable "aws_region" {
  type        = string
  default     = "us-east-1"
  description = "Primary AWS region for NyxOS infrastructure"
}

variable "environment" {
  type        = string
  default     = "qa"
  description = "Target environment name (qa or prod)"
}

variable "vpc_cidr" {
  type        = string
  default     = "10.10.0.0/16"
  description = "CIDR block for the NyxOS VPC"
}

variable "ecr_repositories" {
  type        = list(string)
  description = "Immutable container repositories stored in Amazon ECR"
  default = [
    "nyxos/hello-world",
    "nyxos/discovery-service",
    "nyxos/identity-service",
    "nyxos/ticketing-service",
    "nyxos/web-frontend",
    "nyxos/n8n",
    "nyxos/charts"
  ]
}