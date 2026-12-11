provider "aws" {
  region = var.aws_region

  default_tags {
    tags = {
      Project     = "nyxos"
      Environment = var.environment
      Layer       = "compute"
      ManagedBy   = "terraform"
      CostCenter  = "university"
    }
  }
}

data "terraform_remote_state" "foundation" {
  backend = "s3"

  config = {
    bucket = var.tfstate_bucket
    key    = var.foundation_state_key
    region = var.aws_region
  }
}

data "aws_iam_role" "lab_role" {
  name = var.lab_role_name
}

locals {
  name_prefix  = "nyxos-${var.environment}"
  eks_role_arn = data.aws_iam_role.lab_role.arn

  vpc_id                  = data.terraform_remote_state.foundation.outputs.vpc_id
  vpc_cidr                = data.terraform_remote_state.foundation.outputs.vpc_cidr
  public_subnet_ids       = data.terraform_remote_state.foundation.outputs.public_subnet_ids
  private_data_subnet_ids = data.terraform_remote_state.foundation.outputs.private_data_subnet_ids
  api_gateway_id          = data.terraform_remote_state.foundation.outputs.api_gateway_id
  api_gateway_url         = data.terraform_remote_state.foundation.outputs.api_gateway_url
  ecr_repository_urls     = data.terraform_remote_state.foundation.outputs.ecr_repository_urls
  artifacts_bucket_name   = data.terraform_remote_state.foundation.outputs.artifacts_bucket_name
  dynamodb_tickets_table  = data.terraform_remote_state.foundation.outputs.dynamodb_tickets_table
}

# --- Launch Template enabling IMDS hop limit = 2 so pods inherit LabRole for DynamoDB ---
resource "aws_launch_template" "eks_spot_nodes" {
  name_prefix = "${local.name_prefix}-eks-node-"

  metadata_options {
    http_endpoint               = "enabled"
    http_tokens                 = "optional"
    http_put_response_hop_limit = 2
  }

  tag_specifications {
    resource_type = "instance"
    tags = {
      Name = "${local.name_prefix}-eks-spot-node"
    }
  }
}

# --- Amazon EKS Cluster + Managed Auto Scaling Group (Spot Nodes) ---
resource "aws_eks_cluster" "main" {
  name     = "${local.name_prefix}-eks"
  role_arn = local.eks_role_arn
  version  = "1.31"

  vpc_config {
    subnet_ids              = local.public_subnet_ids
    endpoint_public_access  = true
    endpoint_private_access = true
  }
}

resource "aws_eks_node_group" "spot_nodes" {
  cluster_name    = aws_eks_cluster.main.name
  node_group_name = "${local.name_prefix}-spot-ng"
  node_role_arn   = local.eks_role_arn
  subnet_ids      = local.public_subnet_ids
  capacity_type   = "SPOT"
  ami_type        = "AL2023_x86_64_STANDARD"
  instance_types  = var.eks_instance_types

  launch_template {
    id      = aws_launch_template.eks_spot_nodes.id
    version = aws_launch_template.eks_spot_nodes.latest_version
  }

  scaling_config {
    desired_size = var.eks_desired_size
    max_size     = var.eks_max_size
    min_size     = var.eks_min_size
  }

  update_config {
    max_unavailable = 1
  }
}

# --- Core Application Namespace ---
resource "kubernetes_namespace" "nyxos_core" {
  metadata {
    name = "nyxos-core"
  }

  depends_on = [aws_eks_node_group.spot_nodes]
}