variable "aws_region" {
  type        = string
  default     = "us-east-1"
  description = "Primary AWS region"
}

variable "environment" {
  type        = string
  default     = "prod"
  description = "Target environment name (qa or prod)"
}

variable "tfstate_bucket" {
  type        = string
  default     = "nyxos-tfstate-prod-account3"
  description = "S3 bucket storing Terraform remote state files"
}

variable "foundation_state_key" {
  type        = string
  default     = "prod/foundation/terraform.tfstate"
  description = "S3 key of the persistent foundation layer tfstate"
}

variable "lab_role_name" {
  type        = string
  default     = "LabRole"
  description = "IAM role reused in AWS Academy Learner Lab"
}

variable "bastion_key_name" {
  type        = string
  default     = "vockey"
  description = "EC2 Key Pair name used for Bastion and ProxyJump SSH access"
}

variable "allowed_ssh_cidr" {
  type        = string
  default     = "0.0.0.0/0"
  description = "CIDR allowed to connect to the Bastion Host over SSH (restrict to your IP when possible)"
}

variable "eks_min_size" {
  type        = number
  default     = 1
  description = "Minimum nodes in the EKS Auto Scaling Group"
}

variable "eks_desired_size" {
  type        = number
  default     = 2
  description = "Desired nodes in the EKS Auto Scaling Group (set to 0 when pausing)"
}

variable "eks_max_size" {
  type        = number
  default     = 4
  description = "Maximum nodes in the EKS Auto Scaling Group during 100K load tests"
}

variable "eks_instance_types" {
  type        = list(string)
  default     = ["t3.medium"]
  description = "EC2 Spot instance types for EKS worker nodes"
}

variable "api_throttling_rate_limit" {
  type        = number
  default     = 5000
  description = "API Gateway steady-state requests per second (high in QA for 100K stress tests)"
}

variable "api_throttling_burst_limit" {
  type        = number
  default     = 2000
  description = "API Gateway burst capacity"
}

variable "web_frontend_image_tag" {
  type        = string
  default     = "v0.1.0"
  description = "Immutable SemVer tag of the web-frontend image in ECR"
}