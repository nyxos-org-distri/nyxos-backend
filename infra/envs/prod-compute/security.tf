data "aws_ami" "al2023" {
  most_recent = true
  owners      = ["amazon"]

  filter {
    name   = "name"
    values = ["al2023-ami-2023.*-x86_64"]
  }
}

data "aws_ami" "ubuntu_2404" {
  most_recent = true
  owners      = ["099720109477"] # Canonical

  filter {
    name   = "name"
    values = ["ubuntu/images/hvm-ssd-gp3/ubuntu-noble-24.04-amd64-server-*"]
  }
}

# --- Bastion Host (Public Subnet) + Lightweight NAT for Private Subnets ---
resource "aws_security_group" "bastion" {
  name        = "${local.name_prefix}-bastion-sg"
  description = "Allow SSH into Bastion and NAT forwarding from private subnets"
  vpc_id      = local.vpc_id

  ingress {
    description = "SSH access to Bastion Host"
    from_port   = 22
    to_port     = 22
    protocol    = "tcp"
    cidr_blocks = [var.allowed_ssh_cidr]
  }

  ingress {
    description = "Outbound NAT traffic from private VPC subnets"
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = [local.vpc_cidr]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

resource "aws_instance" "bastion" {
  ami                         = data.aws_ami.al2023.id
  instance_type               = "t3.micro"
  key_name                    = var.bastion_key_name
  subnet_id                   = local.public_subnet_ids[0]
  vpc_security_group_ids      = [aws_security_group.bastion.id]
  associate_public_ip_address = true
  source_dest_check           = false

  user_data = <<-EOF
    #!/bin/bash
    set -euo pipefail
    dnf install -y iptables-services
    echo "net.ipv4.ip_forward = 1" > /etc/sysctl.d/99-nat.conf
    sysctl -p /etc/sysctl.d/99-nat.conf
    PRIMARY_IF=$(ip route show default | awk '{print $5; exit}')
    iptables -t nat -A POSTROUTING -o "$PRIMARY_IF" -j MASQUERADE
    service iptables save
    systemctl enable --now iptables
  EOF

  tags = {
    Name = "${local.name_prefix}-bastion"
    Role = "bastion-nat"
  }
}

resource "aws_route_table" "private_data" {
  vpc_id = local.vpc_id

  route {
    cidr_block           = "0.0.0.0/0"
    network_interface_id = aws_instance.bastion.primary_network_interface_id
  }

  tags = {
    Name = "${local.name_prefix}-private-data-rt"
  }
}

resource "aws_route_table_association" "private_data" {
  count          = length(local.private_data_subnet_ids)
  subnet_id      = local.private_data_subnet_ids[count.index]
  route_table_id = aws_route_table.private_data.id
}

# --- Active Directory Plan B: Samba AD DC in PRIVATE Subnet (No Public IP) ---
resource "random_password" "ad_admin" {
  length           = 16
  min_upper        = 2
  min_lower        = 2
  min_numeric      = 2
  min_special      = 2
  override_special = "!@#%^*()-_=+"
}

resource "aws_security_group" "samba_ad" {
  name        = "${local.name_prefix}-ad-sg"
  description = "Allow LDAPS/LDAP/DNS from VPC and SSH exclusively from Bastion SG"
  vpc_id      = local.vpc_id

  ingress {
    description     = "SSH only via Bastion ProxyJump"
    from_port       = 22
    to_port         = 22
    protocol        = "tcp"
    security_groups = [aws_security_group.bastion.id]
  }

  ingress {
    description = "LDAPS"
    from_port   = 636
    to_port     = 636
    protocol    = "tcp"
    cidr_blocks = [local.vpc_cidr]
  }

  ingress {
    description = "LDAP"
    from_port   = 389
    to_port     = 389
    protocol    = "tcp"
    cidr_blocks = [local.vpc_cidr]
  }

  ingress {
    description = "DNS TCP"
    from_port   = 53
    to_port     = 53
    protocol    = "tcp"
    cidr_blocks = [local.vpc_cidr]
  }

  ingress {
    description = "DNS UDP"
    from_port   = 53
    to_port     = 53
    protocol    = "udp"
    cidr_blocks = [local.vpc_cidr]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

resource "aws_instance" "samba_ad" {
  ami                         = data.aws_ami.ubuntu_2404.id
  instance_type               = "t3.small"
  key_name                    = var.bastion_key_name
  subnet_id                   = local.private_data_subnet_ids[0]
  vpc_security_group_ids      = [aws_security_group.samba_ad.id]
  associate_public_ip_address = false

  depends_on = [aws_route_table_association.private_data]

  user_data = <<-EOF
    #!/bin/bash
    set -euo pipefail
    export DEBIAN_FRONTEND=noninteractive

    hostnamectl set-hostname ad.corp.nyxos.local
    apt-get update -y
    apt-get install -y samba smbclient krb5-user winbind dnsutils ldap-utils

    systemctl stop smbd nmbd winbind || true
    systemctl disable smbd nmbd winbind || true
    systemctl stop systemd-resolved || true
    systemctl disable systemd-resolved || true

    rm -f /etc/samba/smb.conf /etc/resolv.conf
    echo "nameserver 8.8.8.8" > /etc/resolv.conf

    samba-tool domain provision \
      --use-rfc2307 \
      --realm=CORP.NYXOS.LOCAL \
      --domain=NYXOS \
      --server-role=dc \
      --dns-backend=SAMBA_INTERNAL \
      --adminpass='${random_password.ad_admin.result}'

    cp /var/lib/samba/private/krb5.conf /etc/krb5.conf
    systemctl unmask samba-ad-dc
    systemctl enable --now samba-ad-dc

    sleep 5
    samba-tool group add NyxOS-Guests || true
    samba-tool group add NyxOS-Admins || true
    samba-tool group add NyxOS-Staff  || true
  EOF

  tags = {
    Name = "${local.name_prefix}-samba-ad"
    Tier = "private"
  }
}

resource "aws_secretsmanager_secret" "ad_credentials" {
  name                    = "${local.name_prefix}/ad/admin"
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "ad_credentials" {
  secret_id = aws_secretsmanager_secret.ad_credentials.id
  secret_string = jsonencode({
    domain     = "corp.nyxos.local"
    base_dn    = "DC=corp,DC=nyxos,DC=local"
    bind_dn    = "CN=Administrator,CN=Users,DC=corp,DC=nyxos,DC=local"
    password   = random_password.ad_admin.result
    private_ip = aws_instance.samba_ad.private_ip
    ldaps_url  = "ldaps://${aws_instance.samba_ad.private_ip}:636"
  })
}