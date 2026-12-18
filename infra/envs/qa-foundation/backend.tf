terraform {
  required_version = ">= 1.10.0"

  backend "s3" {
    bucket  = "nyxos-tfstate-751763664376"
    key     = "qa/foundation/terraform.tfstate"
    region  = "us-east-1"
    encrypt = true
  }

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.80"
    }
  }
}