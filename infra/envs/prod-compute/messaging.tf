provider "kubernetes" {
  host                   = aws_eks_cluster.main.endpoint
  cluster_ca_certificate = base64decode(aws_eks_cluster.main.certificate_authority[0].data)
  token                  = data.aws_eks_cluster_auth.main.token
}

resource "kubernetes_namespace" "messaging" {
  metadata {
    name = "nyxos-messaging"
  }
  depends_on = [aws_eks_node_group.spot_nodes]
}

# --- RabbitMQ (Commands broker - Lean Mode in EKS) ---
resource "random_password" "rabbitmq_pass" {
  length  = 16
  special = false
}

resource "aws_secretsmanager_secret" "rabbitmq_credentials" {
  name                    = "${local.name_prefix}/rabbitmq/credentials"
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "rabbitmq_credentials" {
  secret_id = aws_secretsmanager_secret.rabbitmq_credentials.id
  secret_string = jsonencode({
    host     = "rabbitmq.nyxos-messaging.svc.cluster.local"
    port     = 5672
    username = "nyxos"
    password = random_password.rabbitmq_pass.result
  })
}

resource "kubernetes_deployment" "rabbitmq" {
  metadata {
    name      = "rabbitmq"
    namespace = kubernetes_namespace.messaging.metadata[0].name
    labels    = { app = "rabbitmq" }
  }

  spec {
    replicas = 1
    selector {
      match_labels = { app = "rabbitmq" }
    }
    template {
      metadata {
        labels = { app = "rabbitmq" }
      }
      spec {
        container {
          name  = "rabbitmq"
          image = "public.ecr.aws/docker/library/rabbitmq:3.13-management-alpine"

          env {
            name  = "RABBITMQ_DEFAULT_USER"
            value = "nyxos"
          }
          env {
            name  = "RABBITMQ_DEFAULT_PASS"
            value = random_password.rabbitmq_pass.result
          }

          port {
            name           = "amqp"
            container_port = 5672
          }
          port {
            name           = "management"
            container_port = 15672
          }

          resources {
            requests = {
              cpu    = "100m"
              memory = "128Mi"
            }
            limits = {
              cpu    = "300m"
              memory = "384Mi"
            }
          }
        }
      }
    }
  }
}

resource "kubernetes_service" "rabbitmq" {
  metadata {
    name      = "rabbitmq"
    namespace = kubernetes_namespace.messaging.metadata[0].name
  }
  spec {
    selector = { app = "rabbitmq" }
    port {
      name        = "amqp"
      port        = 5672
      target_port = 5672
    }
    port {
      name        = "management"
      port        = 15672
      target_port = 15672
    }
  }
}

# --- Apache Kafka (Events broker - KRaft single-node Lean Mode in EKS) ---
resource "kubernetes_deployment" "kafka" {
  metadata {
    name      = "kafka"
    namespace = kubernetes_namespace.messaging.metadata[0].name
    labels    = { app = "kafka" }
  }

  spec {
    replicas = 1
    selector {
      match_labels = { app = "kafka" }
    }
    template {
      metadata {
        labels = { app = "kafka" }
      }
      spec {
        container {
          name  = "kafka"
          image = "apache/kafka:3.8.1"

          env {
            name  = "KAFKA_NODE_ID"
            value = "1"
          }
          env {
            name  = "KAFKA_PROCESS_ROLES"
            value = "broker,controller"
          }
          env {
            name  = "KAFKA_LISTENERS"
            value = "PLAINTEXT://:9092,CONTROLLER://:9093"
          }
          env {
            name  = "KAFKA_ADVERTISED_LISTENERS"
            value = "PLAINTEXT://kafka.nyxos-messaging.svc.cluster.local:9092"
          }
          env {
            name  = "KAFKA_CONTROLLER_LISTENER_NAMES"
            value = "CONTROLLER"
          }
          env {
            name  = "KAFKA_LISTENER_SECURITY_PROTOCOL_MAP"
            value = "CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT"
          }
          env {
            name  = "KAFKA_CONTROLLER_QUORUM_VOTERS"
            value = "1@localhost:9093"
          }
          env {
            name  = "KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR"
            value = "1"
          }
          env {
            name  = "KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR"
            value = "1"
          }
          env {
            name  = "KAFKA_TRANSACTION_STATE_LOG_MIN_ISR"
            value = "1"
          }
          env {
            name  = "KAFKA_AUTO_CREATE_TOPICS_ENABLE"
            value = "true"
          }

          port {
            name           = "kafka"
            container_port = 9092
          }

          resources {
            requests = {
              cpu    = "150m"
              memory = "384Mi"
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
}

resource "kubernetes_service" "kafka" {
  metadata {
    name      = "kafka"
    namespace = kubernetes_namespace.messaging.metadata[0].name
  }
  spec {
    selector = { app = "kafka" }
    port {
      name        = "kafka"
      port        = 9092
      target_port = 9092
    }
  }
}