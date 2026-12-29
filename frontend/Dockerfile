FROM node:22-alpine AS build
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY . .
RUN npm run build

FROM nginx:alpine

COPY nginx.conf /etc/nginx/conf.d/default.conf

COPY --from=build /app/dist /usr/share/nginx/html

# Run the master process as the unprivileged nginx user too: it only needs its cache and pid file.
# Port 80 still works because Docker lets containers bind low ports without root.
RUN chown -R nginx:nginx /var/cache/nginx \
    && touch /run/nginx.pid && chown nginx:nginx /run/nginx.pid \
    && sed -i '/^user /d' /etc/nginx/nginx.conf
USER nginx

EXPOSE 80

HEALTHCHECK --interval=10s --timeout=3s --start-period=5s --retries=3 \
    CMD wget -q -O /dev/null http://127.0.0.1/healthz || exit 1
