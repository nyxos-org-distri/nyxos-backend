# --- Kubernetes Ingress Routes (NGINX Ingress Controller) ---
resource "kubernetes_ingress_v1" "nyxos_core" {
  metadata {
    name      = "nyxos-core-ingress"
    namespace = "nyxos-core"
  }

  spec {
    ingress_class_name = "nginx"

    rule {
      http {
        path {
          path      = "/api/v1/auth"
          path_type = "Prefix"
          backend {
            service {
              name = "identity-service"
              port { number = 80 }
            }
          }
        }
        path {
          path      = "/api/v1/users"
          path_type = "Prefix"
          backend {
            service {
              name = "identity-service"
              port { number = 80 }
            }
          }
        }
        path {
          path      = "/.well-known"
          path_type = "Prefix"
          backend {
            service {
              name = "identity-service"
              port { number = 80 }
            }
          }
        }
        path {
          path      = "/api/v1/events"
          path_type = "Prefix"
          backend {
            service {
              name = "ticketing-service"
              port { number = 80 }
            }
          }
        }
        path {
          path      = "/api/v1/orders"
          path_type = "Prefix"
          backend {
            service {
              name = "ticketing-service"
              port { number = 80 }
            }
          }
        }
        path {
          path      = "/api/v1/tickets"
          path_type = "Prefix"
          backend {
            service {
              name = "ticketing-service"
              port { number = 80 }
            }
          }
        }
        path {
          path      = "/api/v1/hello"
          path_type = "Prefix"
          backend {
            service {
              name = "hello-world"
              port { number = 80 }
            }
          }
        }
      }
    }
  }

  depends_on = [helm_release.ingress_nginx]
}

# Read NGINX Ingress Controller AWS LoadBalancer hostname
data "kubernetes_service_v1" "ingress_nginx" {
  metadata {
    name      = "ingress-nginx-controller"
    namespace = "ingress"
  }
  depends_on = [helm_release.ingress_nginx]
}

locals {
  nginx_lb_hostname = data.kubernetes_service_v1.ingress_nginx.status[0].load_balancer[0].ingress[0].hostname
}

# --- Amazon API Gateway v2 (HTTP API) with CORS and Rate Limiting ---
resource "aws_apigatewayv2_api" "nyxos" {
  name          = "${local.name_prefix}-api-gateway"
  protocol_type = "HTTP"
  description   = "NyxOS QA Edge API Gateway with CORS and throttling"

  cors_configuration {
    allow_origins = ["*"]
    allow_methods = ["GET", "POST", "PUT", "DELETE", "OPTIONS"]
    allow_headers = ["Authorization", "Content-Type", "Idempotency-Key"]
    max_age       = 300
  }
}

resource "aws_apigatewayv2_integration" "nginx_proxy" {
  api_id                 = aws_apigatewayv2_api.nyxos.id
  integration_type       = "HTTP_PROXY"
  integration_method     = "ANY"
  integration_uri        = "http://${local.nginx_lb_hostname}"
  payload_format_version = "1.0"
}

resource "aws_apigatewayv2_route" "default_proxy" {
  api_id    = aws_apigatewayv2_api.nyxos.id
  route_key = "$default"
  target    = "integrations/${aws_apigatewayv2_integration.nginx_proxy.id}"
}

resource "aws_apigatewayv2_stage" "default" {
  api_id      = aws_apigatewayv2_api.nyxos.id
  name        = "$default"
  auto_deploy = true

  default_route_settings {
    throttling_burst_limit = 50
    throttling_rate_limit  = 25
  }
}