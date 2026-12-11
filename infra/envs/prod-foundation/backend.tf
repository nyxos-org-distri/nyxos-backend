terraform {
  required_version = ">= 1.10.0"

  # Initialize on PROD Account 3 with:
  # terraform init -backend-config="bucket=nyxos-tfstate-<PROD_ACCOUNT_ID>"
  backend "s3" {
    key     = "prod/foundation/terraform.tfstate"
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
