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

variable "custom_domain_name" {
  type        = string
  default     = ""
  description = "Optional custom DNS domain provided by instructor (e.g. qa.nyxos.example.com)"
}

variable "custom_domain_cert_validated" {
  type        = bool
  default     = false
  description = "Set to true after the instructor creates the ACM DNS validation CNAME"
}

variable "ecr_repositories" {
  type        = list(string)
  description = "Immutable container repositories stored in Amazon ECR"
  default = [
    "nyxos/hello-world",
    "nyxos/discovery-service",
    "nyxos/identity-service",
    "nyxos/ticketing-service",
    "nyxos/venue-events-service",
    "nyxos/access-control-service",
    "nyxos/web-frontend",
    "nyxos/n8n",
    "nyxos/charts"
  ]
}
