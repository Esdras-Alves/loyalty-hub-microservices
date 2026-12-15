# syntax=docker/dockerfile:1
# Uma imagem por micro-frontend: docker build --build-arg APP=account .
FROM node:24-alpine AS build
ARG APP
WORKDIR /app
COPY package.json package-lock.json ./
COPY packages/shared/package.json packages/shared/
COPY apps/shell/package.json apps/shell/
COPY apps/account/package.json apps/account/
COPY apps/partner/package.json apps/partner/
RUN npm ci
COPY tsconfig.json vite.shared.ts ./
COPY packages packages
COPY apps/${APP} apps/${APP}
RUN npm run build -w @loyalty/${APP}

FROM nginxinc/nginx-unprivileged:1.29-alpine
ARG APP
# Correções de segurança do Alpine posteriores à imagem base
USER root
RUN apk upgrade --no-cache
USER 101
ENV API_URL=http://localhost:8080 \
    OIDC_AUTHORITY=http://localhost:8180/realms/loyalty \
    OIDC_CLIENT_ID=loyalty-web \
    REMOTES=[]
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/apps/${APP}/dist /usr/share/nginx/html
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=5s --retries=6 \
  CMD wget -qO /dev/null http://127.0.0.1:8080/healthz || exit 1
