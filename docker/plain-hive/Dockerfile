# A throwaway Linux server to point Waggle at. Password login: beekeeper / waggle
FROM ubuntu:24.04

RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
      openssh-server procps iproute2 coreutils \
 && rm -rf /var/lib/apt/lists/* \
 && mkdir -p /run/sshd \
 && useradd -m -s /bin/bash beekeeper \
 && echo 'beekeeper:waggle' | chpasswd

COPY waggle.conf /etc/ssh/sshd_config.d/waggle.conf

EXPOSE 22
CMD ["/usr/sbin/sshd", "-D", "-e"]
