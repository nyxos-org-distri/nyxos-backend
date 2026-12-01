provider "aws" {
  region = var.aws_region

  default_tags {
    tags = {
      Project     = "nyxos"
      Environment = var.environment
      ManagedBy   = "terraform"
      CostCenter  = "university"
    }
  }
}

data "aws_availability_zones" "available" {
  state = "available"
}

data "aws_iam_role" "lab_role" {
  count = var.account_mode == "academy" ? 1 : 0
  name  = var.lab_role_name
}

locals {
  name_prefix  = "nyxos-${var.environment}"
  azs          = slice(data.aws_availability_zones.available.names, 0, 2)
  eks_role_arn = data.aws_iam_role.lab_role[0].arn
}

# --- VPC (Lean Mode QA: Multi-AZ public subnets, no NAT Gateway) ---
resource "aws_vpc" "main" {
  cidr_block           = "10.10.0.0/16"
  enable_dns_hostnames = true
  enable_dns_support   = true

  tags = {
    Name = "${local.name_prefix}-vpc"
  }
}

resource "aws_internet_gateway" "igw" {
  vpc_id = aws_vpc.main.id

  tags = {
    Name = "${local.name_prefix}-igw"
  }
}

resource "aws_subnet" "public" {
  count                   = 2
  vpc_id                  = aws_vpc.main.id
  cidr_block              = cidrsubnet(aws_vpc.main.cidr_block, 8, count.index)
  availability_zone       = local.azs[count.index]
  map_public_ip_on_launch = true

  tags = {
    Name                                             = "${local.name_prefix}-public-${local.azs[count.index]}"
    "kubernetes.io/role/elb"                         = "1"
    "kubernetes.io/cluster/${local.name_prefix}-eks" = "shared"
  }
}

resource "aws_subnet" "private_data" {
  count             = 2
  vpc_id            = aws_vpc.main.id
  cidr_block        = cidrsubnet(aws_vpc.main.cidr_block, 8, count.index + 10)
  availability_zone = local.azs[count.index]

  tags = {
    Name = "${local.name_prefix}-data-${local.azs[count.index]}"
  }
}

resource "aws_route_table" "public" {
  vpc_id = aws_vpc.main.id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.igw.id
  }

  tags = {
    Name = "${local.name_prefix}-public-rt"
  }
}

resource "aws_route_table_association" "public" {
  count          = 2
  subnet_id      = aws_subnet.public[count.index].id
  route_table_id = aws_route_table.public.id
}

# --- ECR Repositories (immutable tags + scan on push) ---
resource "aws_ecr_repository" "repos" {
  for_each             = toset(var.ecr_repositories)
  name                 = each.value
  image_tag_mutability = "IMMUTABLE"
  force_delete         = var.environment == "qa"

  image_scanning_configuration {
    scan_on_push = true
  }
}

resource "aws_ecr_lifecycle_policy" "cleanup" {
  for_each   = aws_ecr_repository.repos
  repository = each.value.name

  policy = jsonencode({
    rules = [
      {
        rulePriority = 1
        description  = "Keep last 10 images to control storage cost"
        selection = {
          tagStatus   = "any"
          countType   = "imageCountMoreThan"
          countNumber = 10
        }
        action = {
          type = "expire"
        }
      }
    ]
  })
}

# --- Amazon EKS Cluster (Spot Nodes, LabRole) ---
resource "aws_eks_cluster" "main" {
  name     = "${local.name_prefix}-eks"
  role_arn = local.eks_role_arn
  version  = "1.31"

  vpc_config {
    subnet_ids              = aws_subnet.public[*].id
    endpoint_public_access  = true
    endpoint_private_access = true
  }
}

resource "aws_eks_node_group" "spot_nodes" {
  cluster_name    = aws_eks_cluster.main.name
  node_group_name = "${local.name_prefix}-spot-ng"
  node_role_arn   = local.eks_role_arn
  subnet_ids      = aws_subnet.public[*].id
  capacity_type   = "SPOT"
  instance_types  = var.eks_instance_types

  scaling_config {
    desired_size = var.eks_desired_size
    max_size     = 3
    min_size     = 0
  }

  update_config {
    max_unavailable = 1
  }
}
