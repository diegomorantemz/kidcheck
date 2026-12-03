# Despliegue en AWS

Arquitectura usada para la demo: una sola instancia EC2 con Docker Compose.

```text
Celular / navegador
        │ HTTPS
      Caddy
   ┌────┴────┐
 panel      api
   └────┬────┘
      MySQL
```

## 1. Crear la instancia

- Ubuntu 26.04 LTS (24.04 o superior también funciona).
- c7i-flex.large (2 vCPU, 4 GB), que es la instancia usada en la demo. Una
  instancia t3.medium también alcanza para este despliegue.
- 30 GB gp3.
- Security Group:
  - SSH 22 desde tu IP.
  - HTTP 80 desde cualquier lugar.
  - HTTPS 443 desde cualquier lugar.
- Asociar una Elastic IP para que la dirección no cambie.

## 2. Preparar el servidor

```bash
sudo apt update
sudo apt install -y git curl
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker ubuntu
newgrp docker

git clone https://github.com/diegomorantemz/kidcheck.git
cd kidcheck
```

## 3. Configurar variables

Crea `.env` con valores propios:

```dotenv
DB_PASSWORD=cambia-esta-clave
JWT_SECRET=cambia-este-secreto-de-32-bytes
PANEL_HOST=panel.TU_IP.sslip.io
API_HOST=api.TU_IP.sslip.io
CORS_ORIGINS=https://panel.TU_IP.sslip.io
WEB_PUBLIC_URL=https://panel.TU_IP.sslip.io
WEB_ORIGIN=https://panel.TU_IP.sslip.io
```

Los hostnames `sslip.io` resuelven automáticamente a la IP indicada y permiten
obtener certificados HTTPS sin comprar un dominio.

## 4. Levantar los servicios

```bash
docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.prod.yml ps
docker compose -f docker-compose.prod.yml logs --tail=80 caddy
```

Comprobar:

```bash
curl -s https://api.TU_IP.sslip.io/actuator/health
curl -I https://panel.TU_IP.sslip.io/login
```

## 5. APK

Compilar en el PC con la URL pública:

```bash
cd android
KIDCHECK_API_URL=https://api.TU_IP.sslip.io ./gradlew :app:assembleDebug
```

El APK se publica en el servidor como:

```text
https://panel.TU_IP.sslip.io/kidcheck.apk
```

Para ello, copiar el APK a `apk/kidcheck.apk` y mantener el volumen `./apk:/srv:ro`
del servicio Caddy.

## 6. Operación

```bash
# Copia de seguridad
docker compose -f docker-compose.prod.yml exec -T db sh -c \
  'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" kidcheck' \
  > respaldo-$(date +%F).sql

# Ver logs
docker compose -f docker-compose.prod.yml logs -f --tail=100 api caddy

# Detener
docker compose -f docker-compose.prod.yml down
```

No publiques MySQL ni los puertos internos de la API o del panel. Solo Caddy
debe quedar expuesto en 80/443.
