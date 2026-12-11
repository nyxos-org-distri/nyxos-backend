provider "aws" {
  region = var.aws_region

  default_tags {
    tags = {
      Project     = "nyxos"
      Environment = var.environment
      Layer       = "foundation"
      ManagedBy   = "terraform"
      CostCenter  = "university"
    }
  }
}

data "aws_caller_identity" "current" {}

data "aws_availability_zones" "available" {
  state = "available"
}

locals {
  name_prefix = "nyxos-${var.environment}"
  azs         = slice(data.aws_availability_zones.available.names, 0, 2)
  account_id  = data.aws_caller_identity.current.account_id
}

# --- VPC and Multi-AZ Subnets (Public Edge + Private Data) ---
resource "aws_vpc" "main" {
  cidr_block           = var.vpc_cidr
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
    Tier                                             = "public"
    "kubernetes.io/role/elb"                         = "1"
    "kubernetes.io/cluster/${local.name_prefix}-eks" = "shared"
  }
}

resource "aws_subnet" "private_data" {
  count                   = 2
  vpc_id                  = aws_vpc.main.id
  cidr_block              = cidrsubnet(aws_vpc.main.cidr_block, 8, count.index + 10)
  availability_zone       = local.azs[count.index]
  map_public_ip_on_launch = false

  tags = {
    Name = "${local.name_prefix}-private-data-${local.azs[count.index]}"
    Tier = "private"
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

# --- Persistent Amazon API Gateway v2 (Stable HTTPS URL across compute restarts) ---
resource "aws_apigatewayv2_api" "nyxos" {
  name          = "${local.name_prefix}-api-gateway"
  protocol_type = "HTTP"
  description   = "NyxOS persistent edge API Gateway with stable HTTPS URL"

  cors_configuration {
    allow_origins = ["*"]
    allow_methods = ["GET", "POST", "PUT", "DELETE", "OPTIONS"]
    allow_headers = ["Authorization", "Content-Type", "Idempotency-Key"]
    max_age       = 300
  }
}

# --- Persistent Amazon ECR Repositories (Immutable SemVer tags + vulnerability scan) ---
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
        description  = "Keep last 10 SemVer images to control storage cost"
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

# --- Persistent S3 Bucket for Frontend Release Artifacts (Web, Mobile, Desktop) ---
# AWS Academy Learner Lab SCP explicitly denies s3:GetBucketObjectLockConfiguration,
# which blocks aws_s3_bucket state refresh. Provision idempotently via AWS CLI while
# Terraform manages versioning, encryption, and public access block.
resource "terraform_data" "artifacts_bucket" {
  input = "${local.name_prefix}-artifacts-${local.account_id}"

  provisioner "local-exec" {
    command = "aws s3api head-bucket --bucket ${local.name_prefix}-artifacts-${local.account_id} 2>/dev/null || aws s3api create-bucket --bucket ${local.name_prefix}-artifacts-${local.account_id} --region ${var.aws_region}"
  }
}

resource "aws_s3_bucket_versioning" "artifacts" {
  bucket = terraform_data.artifacts_bucket.output

  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_server_side_encryption_configuration" "artifacts" {
  bucket = terraform_data.artifacts_bucket.output

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_public_access_block" "artifacts" {
  bucket                  = terraform_data.artifacts_bucket.output
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

# --- Persistent DynamoDB Read Model (CQRS query side, pay-per-request = $0 idle) ---
resource "aws_dynamodb_table" "tickets_read" {
  name         = "${local.name_prefix}-tickets-read"
  billing_mode = "PAY_PER_REQUEST"
  hash_key     = "ticketId"

  attribute {
    name = "ticketId"
    type = "S"
  }

  attribute {
    name = "userId"
    type = "S"
  }

  attribute {
    name = "eventId"
    type = "S"
  }

  global_secondary_index {
    name            = "gsi-user-tickets"
    hash_key        = "userId"
    projection_type = "ALL"
  }

  global_secondary_index {
    name            = "gsi-event-tickets"
    hash_key        = "eventId"
    projection_type = "ALL"
  }

  point_in_time_recovery {
    enabled = true
  }
}