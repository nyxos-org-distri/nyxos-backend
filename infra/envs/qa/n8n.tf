resource "kubernetes_namespace" "automation" {
  metadata {
    name = "automation"
  }
  depends_on = [aws_eks_node_group.spot_nodes]
}

resource "random_password" "n8n_encryption_key" {
  length  = 32
  special = false
}

resource "aws_secretsmanager_secret" "n8n_credentials" {
  name                    = "${local.name_prefix}/n8n/credentials"
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "n8n_credentials" {
  secret_id = aws_secretsmanager_secret.n8n_credentials.id
  secret_string = jsonencode({
    encryption_key = random_password.n8n_encryption_key.result
    kafka_brokers  = "kafka.nyxos-messaging.svc.cluster.local:9092"
  })
}

resource "kubernetes_secret" "n8n_secrets" {
  metadata {
    name      = "n8n-secrets"
    namespace = kubernetes_namespace.automation.metadata[0].name
  }

  data = {
    N8N_ENCRYPTION_KEY      = random_password.n8n_encryption_key.result
    DB_POSTGRESDB_HOST      = aws_db_instance.shared_postgres.address
    DB_POSTGRESDB_PORT      = "5432"
    DB_POSTGRESDB_DATABASE  = "nyxos"
    DB_POSTGRESDB_USER      = "nyxos_admin"
    DB_POSTGRESDB_PASSWORD  = random_password.rds_master.result
  }
}

resource "kubernetes_deployment" "n8n" {
  metadata {
    name      = "n8n"
    namespace = kubernetes_namespace.automation.metadata[0].name
    labels    = { app = "n8n" }
  }

  spec {
    replicas = 1
    selector {
      match_labels = { app = "n8n" }
    }
    template {
      metadata {
        labels = { app = "n8n" }
      }
      spec {
        container {
          name  = "n8n"
          image = "docker.n8n.io/n8nio/n8n:1.75.2"

          port {
            name           = "http"
            container_port = 5678
          }

          env_from {
            secret_ref {
              name = kubernetes_secret.n8n_secrets.metadata[0].name
            }
          }

          env {
            name  = "DB_TYPE"
            value = "postgresdb"
          }
          env {
            name  = "DB_POSTGRESDB_SSL_ENABLED"
            value = "true"
          }
          env {
            name  = "DB_POSTGRESDB_SSL_REJECT_UNAUTHORIZED"
            value = "false"
          }
          env {
            name  = "N8N_ENFORCE_SETTINGS_FILE_PERMISSIONS"
            value = "true"
          }
          env {
            name  = "DB_TABLE_PREFIX"
            value = "n8n_"
          }
          env {
            name  = "N8N_PORT"
            value = "5678"
          }
          env {
            name  = "N8N_PROTOCOL"
            value = "http"
          }
          env {
            name  = "N8N_SECURE_COOKIE"
            value = "false"
          }
          env {
            name  = "GENERIC_TIMEZONE"
            value = "America/Guayaquil"
          }

          resources {
            requests = {
              cpu    = "100m"
              memory = "256Mi"
            }
            limits = {
              cpu    = "500m"
              memory = "768Mi"
            }
          }
        }
      }
    }
  }

  depends_on = [aws_db_instance.shared_postgres]
}

resource "kubernetes_service" "n8n" {
  metadata {
    name      = "n8n"
    namespace = kubernetes_namespace.automation.metadata[0].name
  }
  spec {
    selector = { app = "n8n" }
    port {
      name        = "http"
      port        = 5678
      target_port = 5678
    }
  }
}