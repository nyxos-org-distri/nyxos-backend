variable "aws_region" {
  type    = string
  default = "us-east-1"
}

variable "environment" {
  type    = string
  default = "qa"
}

variable "account_mode" {
  type        = string
  default     = "academy"
  description = "academy (reuses LabRole) or standard"
}

variable "lab_role_name" {
  type    = string
  default = "LabRole"
}

variable "eks_desired_size" {
  type        = number
  default     = 2
  description = "Set to 0 at the end of a work session to stop EC2 Spot costs"
}

variable "eks_instance_types" {
  type    = list(string)
  default = ["t3.medium"]
}

variable "ecr_repositories" {
  type = list(string)
  default = [
    "nyxos/hello-world",
    "nyxos/discovery-service",
    "nyxos/identity-service",
    "nyxos/ticketing-service",
    "nyxos/n8n",
    "nyxos/charts"
  ]
}
