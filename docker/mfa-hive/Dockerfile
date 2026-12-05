# A server that asks for a password AND a Google Authenticator code (PAM).
# Login: beekeeper / waggle, then the 6-digit code for the test secret in google_authenticator.
FROM ubuntu:24.04

RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
      openssh-server libpam-google-authenticator procps iproute2 coreutils \
 && rm -rf /var/lib/apt/lists/* \
 && mkdir -p /run/sshd \
 && useradd -m -s /bin/bash beekeeper \
 && echo 'beekeeper:waggle' | chpasswd \
 && sed -i 's/^@include common-auth/@include common-auth\nauth required pam_google_authenticator.so/' /etc/pam.d/sshd

COPY waggle.conf /etc/ssh/sshd_config.d/waggle.conf
COPY --chown=beekeeper:beekeeper --chmod=400 google_authenticator /home/beekeeper/.google_authenticator

EXPOSE 22
CMD ["/usr/sbin/sshd", "-D", "-e"]
