variable "enable_custom_domain_mapping" {
  type        = bool
  default     = false
  description = "Set to true once foundation custom_domain_cert_validated = true"
}

resource "aws_apigatewayv2_api_mapping" "custom_domain" {
  count       = var.enable_custom_domain_mapping ? 1 : 0
  api_id      = local.api_gateway_id
  domain_name = data.terraform_remote_state.foundation.outputs.custom_domain_name
  stage       = aws_apigatewayv2_stage.default.id
}
