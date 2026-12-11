resource "kubernetes_config_map" "web_frontend_config" {
  metadata {
    name      = "web-frontend-config"
    namespace = kubernetes_namespace.nyxos_core.metadata[0].name
  }

  data = {
    "config.js" = "window.__NYXOS_CONFIG__ = { env: '${upper(var.environment)}', apiBaseUrl: '' };\n"
  }
}

resource "kubernetes_service" "web_frontend" {
  metadata {
    name      = "web-frontend"
    namespace = kubernetes_namespace.nyxos_core.metadata[0].name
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
    namespace = kubernetes_namespace.nyxos_core.metadata[0].name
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

  depends_on = [helm_release.ingress_nginx]
}

resource "kubernetes_deployment" "web_frontend" {
  wait_for_rollout = false

  metadata {
    name      = "web-frontend"
    namespace = kubernetes_namespace.nyxos_core.metadata[0].name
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
          image             = "${local.ecr_repository_urls["nyxos/web-frontend"]}:${var.web_frontend_image_tag}"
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