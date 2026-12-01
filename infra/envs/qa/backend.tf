terraform {
  required_version = ">= 1.10.0"

  backend "s3" {
    bucket  = "nyxos-tfstate-588700103390"
    key     = "qa/terraform.tfstate"
    region  = "us-east-1"
    encrypt = true
  }
  required_providers {
    aws        = { source = "hashicorp/aws",        version = "~> 5.80" }
    kubernetes = { source = "hashicorp/kubernetes", version = "~> 2.35" }
    helm       = { source = "hashicorp/helm",       version = "~> 2.16" }
    random     = { source = "hashicorp/random",     version = "~> 3.6" }
  }
}
