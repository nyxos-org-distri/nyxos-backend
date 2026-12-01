resource "aws_ecr_repository" "web_frontend" {
  name                 = "nyxos/web-frontend"
  image_tag_mutability = "IMMUTABLE"
  force_delete         = true

  image_scanning_configuration {
    scan_on_push = true
  }
}

resource "aws_ecr_lifecycle_policy" "web_frontend" {
  repository = aws_ecr_repository.web_frontend.name
  policy = jsonencode({
    rules = [{
      rulePriority = 1
      description  = "Keep the last 30 images"
      selection = {
        tagStatus   = "any"
        countType   = "imageCountMoreThan"
        countNumber = 30
      }
      action = { type = "expire" }
    }]
  })
}

resource "kubernetes_config_map" "web_frontend_config" {
  metadata {
    name      = "web-frontend-config"
    namespace = "nyxos-core"
  }

  data = {
    "config.js" = "window.__NYXOS_CONFIG__ = { env: 'QA', apiBaseUrl: '' };\n"
  }
}

resource "kubernetes_service" "web_frontend" {
  metadata {
    name      = "web-frontend"
    namespace = "nyxos-core"
  }

  spec {
    selector = {
      app = "web-frontend"
    }
    port {
      name        = "http"
      port        = 80
      target_port = 80
    }
  }
}

resource "kubernetes_ingress_v1" "web_frontend_ingress" {
  metadata {
    name      = "web-frontend-ingress"
    namespace = "nyxos-core"
  }

  spec {
    ingress_class_name = "nginx"

    rule {
      http {
        path {
          path      = "/"
          path_type = "Prefix"
          backend {
            service {
              name = kubernetes_service.web_frontend.metadata[0].name
              port {
                number = 80
              }
            }
          }
        }
      }
    }
  }
}

output "web_frontend_ecr_url" {
  value = aws_ecr_repository.web_frontend.repository_url
}
resource "kubernetes_deployment" "web_frontend" {
  metadata {
    name      = "web-frontend"
    namespace = "nyxos-core"
    labels = {
      app = "web-frontend"
    }
  }

  spec {
    replicas = 1

    selector {
      match_labels = {
        app = "web-frontend"
      }
    }

    template {
      metadata {
        labels = {
          app = "web-frontend"
        }
      }

      spec {
        container {
          name              = "web-frontend"
          image             = "588700103390.dkr.ecr.us-east-1.amazonaws.com/nyxos/web-frontend:49fe6a3dec9a42e8166ffd0659d58148dc25156b"
          image_pull_policy = "IfNotPresent"

          port {
            container_port = 80
          }

          volume_mount {
            name       = "web-config"
            mount_path = "/usr/share/nginx/html/config.js"
            sub_path   = "config.js"
            read_only  = true
          }

          resources {
            requests = {
              cpu    = "50m"
              memory = "64Mi"
            }
            limits = {
              cpu    = "200m"
              memory = "128Mi"
            }
          }

          readiness_probe {
            http_get {
              path = "/"
              port = 80
            }
            initial_delay_seconds = 5
            period_seconds        = 10
          }

          liveness_probe {
            http_get {
              path = "/"
              port = 80
            }
            initial_delay_seconds = 10
            period_seconds        = 20
          }
        }

        volume {
          name = "web-config"
          config_map {
            name = kubernetes_config_map.web_frontend_config.metadata[0].name
          }
        }
      }
    }
  }
}