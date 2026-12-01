resource "random_password" "rds_master" {
  length           = 20
  special          = true
  override_special = "!#$%&*()-_=+[]{}<>:?"
}

resource "aws_secretsmanager_secret" "rds_credentials" {
  name                    = "${local.name_prefix}/rds/postgres"
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "rds_credentials" {
  secret_id = aws_secretsmanager_secret.rds_credentials.id
  secret_string = jsonencode({
    username = "nyxos_admin"
    password = random_password.rds_master.result
    host     = aws_db_instance.shared_postgres.address
    port     = 5432
    dbname   = "nyxos"
  })
}

resource "aws_db_subnet_group" "data" {
  name       = "${local.name_prefix}-data-subnets"
  subnet_ids = aws_subnet.private_data[*].id
}

resource "aws_security_group" "rds" {
  name        = "${local.name_prefix}-rds-sg"
  description = "Allow PostgreSQL access only from inside the VPC (EKS and Bastion)"
  vpc_id      = aws_vpc.main.id

  ingress {
    from_port   = 5432
    to_port     = 5432
    protocol    = "tcp"
    cidr_blocks = [aws_vpc.main.cidr_block]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

resource "aws_db_instance" "shared_postgres" {
  identifier             = "${local.name_prefix}-postgres"
  engine                 = "postgres"
  engine_version         = "16"
  instance_class         = "db.t3.micro"
  allocated_storage      = 20
  storage_encrypted      = true
  db_name                = "nyxos"
  username               = "nyxos_admin"
  password               = random_password.rds_master.result
  db_subnet_group_name   = aws_db_subnet_group.data.name
  vpc_security_group_ids = [aws_security_group.rds.id]
  publicly_accessible    = false
  multi_az               = false
  skip_final_snapshot    = true
  deletion_protection    = false
}

# DynamoDB Read Model for ticketing-service (CQRS query side)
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