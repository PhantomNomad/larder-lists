# Reverse proxy and HTTPS

The Larder Lists container listens on **127.0.0.1:18090** only. To reach it from phones, put Apache or nginx in front of it with a Let's Encrypt certificate. Passwords must never cross the internet over plain HTTP.

Throughout this guide, replace:

- `larder.example.com` with your subdomain
- `18090` with your port, if you set `LARDER_PORT` in `server/.env`

Example config files are in [`server/deploy/`](../server/deploy).

## 1. Before you start

**Check the port is free:**

```bash
ss -tlnp | grep 18090    # no output means it's free
```

If something already uses it, pick another port and put it in `server/.env`:

```bash
echo "LARDER_PORT=18091" > server/.env
```

**DNS:** create an `A` record for `larder.example.com` pointing at your server's public IP (or a `CNAME` to your main domain). Check it:

```bash
dig +short larder.example.com
```

**Firewall / router:** ports 80 and 443 must reach the server. Port 18090 must **not** be forwarded.

**Start the container:**

```bash
cd server
docker compose up -d --build
curl -s http://127.0.0.1:18090/api/health    # should print a small JSON "healthy" reply
```

---

## 2a. Apache on Arch / EndeavourOS / Manjaro

On Arch-based systems the package is `apache`, the service is `httpd`, and config lives in `/etc/httpd/conf/`. There are no `a2enmod` or `sites-available` helpers; you edit `httpd.conf` directly.

### Install certbot

```bash
sudo pacman -S --needed certbot
```

### Enable the Apache modules

This uncomments the needed `LoadModule` lines (it does nothing to lines already enabled):

```bash
sudo cp /etc/httpd/conf/httpd.conf /etc/httpd/conf/httpd.conf.bak
sudo sed -i 's/^#\(LoadModule \(proxy_module\|proxy_http_module\|ssl_module\|socache_shmcb_module\|headers_module\|rewrite_module\) \)/\1/' /etc/httpd/conf/httpd.conf
grep -E '^LoadModule (proxy|proxy_http|ssl|socache_shmcb|headers|rewrite)_module' /etc/httpd/conf/httpd.conf
```

You should see all six modules listed.

**Apache must listen on port 443.** If you already serve another site over HTTPS, it does. Check:

```bash
grep -rn "^Listen 443" /etc/httpd/conf/
```

If that prints nothing, add it:

```bash
echo "Listen 443" | sudo tee -a /etc/httpd/conf/httpd.conf
```

### Stage 1: HTTP site, used to get the certificate

```bash
sudo mkdir -p /srv/http/letsencrypt
sudo cp server/deploy/apache/larder-http.conf /etc/httpd/conf/extra/larder-http.conf
sudo sed -i 's/larder\.example\.com/larder.jackpoint.ca/g' /etc/httpd/conf/extra/larder-http.conf
echo "Include conf/extra/larder-http.conf" | sudo tee -a /etc/httpd/conf/httpd.conf
sudo apachectl configtest && sudo systemctl reload httpd
```

### Get the certificate

```bash
sudo certbot certonly --webroot -w /srv/http/letsencrypt -d larder.jackpoint.ca
```

Certbot asks for an email address (for expiry warnings) the first time.

### Stage 2: HTTPS site

```bash
sudo cp server/deploy/apache/larder-https.conf /etc/httpd/conf/extra/larder-https.conf
sudo sed -i 's/larder\.example\.com/larder.jackpoint.ca/g' /etc/httpd/conf/extra/larder-https.conf
echo "Include conf/extra/larder-https.conf" | sudo tee -a /etc/httpd/conf/httpd.conf
sudo apachectl configtest && sudo systemctl reload httpd
curl -sI https://larder.jackpoint.ca/api/health | head -1    # expect HTTP/2 200 or HTTP/1.1 200
```

### Automatic renewal

Arch's certbot package doesn't set up renewal itself. First check you don't already have a renewal timer for another site:

```bash
systemctl list-timers --all | grep -i certbot
```

If nothing is listed, install the timer from this repo:

```bash
sudo cp server/deploy/systemd/certbot-renew.service server/deploy/systemd/certbot-renew.timer /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable --now certbot-renew.timer
sudo certbot renew --dry-run
```

If a timer already exists, it renews every certificate certbot manages, including this one. Just make sure it reloads Apache afterwards.

---

## 2b. Apache on Debian / Ubuntu

```bash
sudo apt install certbot
sudo a2enmod proxy proxy_http ssl headers rewrite
sudo mkdir -p /srv/http/letsencrypt
```

The config files work as-is, apart from the log paths: change `/var/log/httpd/` to `/var/log/apache2/` in `larder-https.conf`.

```bash
# Stage 1
sudo cp server/deploy/apache/larder-http.conf /etc/apache2/sites-available/
sudo sed -i 's/larder\.example\.com/larder.yourdomain.com/g' /etc/apache2/sites-available/larder-http.conf
sudo a2ensite larder-http && sudo systemctl reload apache2
sudo certbot certonly --webroot -w /srv/http/letsencrypt -d larder.yourdomain.com

# Stage 2
sudo cp server/deploy/apache/larder-https.conf /etc/apache2/sites-available/
sudo sed -i -e 's/larder\.example\.com/larder.yourdomain.com/g' -e 's#/var/log/httpd/#/var/log/apache2/#g' /etc/apache2/sites-available/larder-https.conf
sudo a2ensite larder-https && sudo apache2ctl configtest && sudo systemctl reload apache2
```

Debian's certbot package installs its own renewal timer. Add the reload hook:

```bash
echo -e '#!/bin/sh\nsystemctl reload apache2' | sudo tee /etc/letsencrypt/renewal-hooks/deploy/reload-apache.sh
sudo chmod +x /etc/letsencrypt/renewal-hooks/deploy/reload-apache.sh
```

---

## 2c. nginx (any distribution)

```bash
# Arch:          sudo pacman -S --needed nginx certbot
# Debian/Ubuntu: sudo apt install nginx certbot
sudo mkdir -p /var/www/letsencrypt
```

Copy the configs to wherever your nginx includes server blocks: `/etc/nginx/sites-available/` plus a symlink in `sites-enabled/` on Debian/Ubuntu, or `/etc/nginx/conf.d/` on most others (make sure `nginx.conf` has `include /etc/nginx/conf.d/*.conf;` inside its `http { }` block).

```bash
# Stage 1
sudo cp server/deploy/nginx/larder-http.conf /etc/nginx/conf.d/
sudo sed -i 's/larder\.example\.com/larder.yourdomain.com/g' /etc/nginx/conf.d/larder-http.conf
sudo nginx -t && sudo systemctl reload nginx
sudo certbot certonly --webroot -w /var/www/letsencrypt -d larder.yourdomain.com

# Stage 2
sudo cp server/deploy/nginx/larder-https.conf /etc/nginx/conf.d/
sudo sed -i 's/larder\.example\.com/larder.yourdomain.com/g' /etc/nginx/conf.d/larder-https.conf
sudo nginx -t && sudo systemctl reload nginx
```

For renewal, use the systemd timer from section 2a, changing `systemctl reload httpd` to `systemctl reload nginx` in `certbot-renew.service` (on Debian/Ubuntu, use the deploy hook approach from 2b instead).

---

## 3. Tell PocketBase it's behind a proxy

Open `https://larder.yourdomain.com/_/` and sign in as superuser:

- **Settings → Application → Application URL:** `https://larder.yourdomain.com`. Links in verification and password-reset emails use this.
- **Settings → Application → trusted proxy / user IP headers:** add `X-Forwarded-For`, so logs and rate limits see real client IPs instead of 127.0.0.1.

In the app, the server address is `https://larder.yourdomain.com`.

## Troubleshooting

| Symptom | Check |
|---|---|
| `502 Bad Gateway` / `503` | Is the container running? `docker compose ps`, then `curl http://127.0.0.1:18090/api/health` |
| Certbot challenge fails | DNS points at you? Port 80 forwarded? Does `http://larder.yourdomain.com/.well-known/acme-challenge/test` reach Apache/nginx (a 404 from your server is fine)? |
| Apache won't start after stage 2 | The certificate path doesn't exist yet. Run certbot first. |
| Changes from other users only show after refresh | Realtime is being buffered: check `flushpackets=on` (Apache) or `proxy_buffering off` (nginx). |
