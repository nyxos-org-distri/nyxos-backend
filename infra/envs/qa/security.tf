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

resource "aws_security_group" "bastion" {
  name        = "${local.name_prefix}-bastion-sg"
  description = "Bastion host security group (outbound only, SSM preferred)"
  vpc_id      = aws_vpc.main.id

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
  subnet_id                   = aws_subnet.public[0].id
  vpc_security_group_ids      = [aws_security_group.bastion.id]
  associate_public_ip_address = true

  tags = {
    Name = "${local.name_prefix}-bastion"
  }
}

# --- Active Directory Plan B: Samba AD DC on EC2 (LDAPS 636 inside VPC) ---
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
  description = "Allow LDAPS/LDAP/Kerberos/DNS only from inside the VPC"
  vpc_id      = aws_vpc.main.id

  ingress {
    description = "LDAPS"
    from_port   = 636
    to_port     = 636
    protocol    = "tcp"
    cidr_blocks = [aws_vpc.main.cidr_block]
  }

  ingress {
    description = "LDAP"
    from_port   = 389
    to_port     = 389
    protocol    = "tcp"
    cidr_blocks = [aws_vpc.main.cidr_block]
  }

  ingress {
    description = "DNS TCP"
    from_port   = 53
    to_port     = 53
    protocol    = "tcp"
    cidr_blocks = [aws_vpc.main.cidr_block]
  }

  ingress {
    description = "DNS UDP"
    from_port   = 53
    to_port     = 53
    protocol    = "udp"
    cidr_blocks = [aws_vpc.main.cidr_block]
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
  subnet_id                   = aws_subnet.public[0].id
  vpc_security_group_ids      = [aws_security_group.samba_ad.id]
  associate_public_ip_address = true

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
  }
}

resource "aws_secretsmanager_secret" "ad_credentials" {
  name                    = "${local.name_prefix}/ad/admin"
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "ad_credentials" {
  secret_id = aws_secretsmanager_secret.ad_credentials.id
  secret_string = jsonencode({
    domain      = "corp.nyxos.local"
    base_dn     = "DC=corp,DC=nyxos,DC=local"
    bind_dn     = "CN=Administrator,CN=Users,DC=corp,DC=nyxos,DC=local"
    password    = random_password.ad_admin.result
    private_ip  = aws_instance.samba_ad.private_ip
    ldaps_url   = "ldaps://${aws_instance.samba_ad.private_ip}:636"
  })
}