# --- Optional Custom Domain TLS (AWS ACM) & API Gateway Custom Domain ---
# Step 1: Apply with custom_domain_name = "qa.nyxos.<domain>" -> share ACM CNAME output with instructor.
# Step 2: Once ACM cert is ISSUED, apply with custom_domain_cert_validated = true -> share target CNAME.

resource "aws_acm_certificate" "custom_domain" {
  count             = var.custom_domain_name != "" ? 1 : 0
  domain_name       = var.custom_domain_name
  validation_method = "DNS"

  lifecycle {
    create_before_destroy = true
  }

  tags = {
    Name = "${local.name_prefix}-acm-cert"
  }
}

resource "aws_apigatewayv2_domain_name" "custom" {
  count       = var.custom_domain_name != "" && var.custom_domain_cert_validated ? 1 : 0
  domain_name = var.custom_domain_name

  domain_name_configuration {
    certificate_arn = aws_acm_certificate.custom_domain[0].arn
    endpoint_type   = "REGIONAL"
    security_policy = "TLS_1_2"
  }
}
