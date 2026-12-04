FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .

# Set these at deploy time for production.
ARG VITE_API_BASE_URL=/api
ARG VITE_WS_BASE_URL=
ARG VITE_PUBLIC_BASE_URL=
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}
ENV VITE_WS_BASE_URL=${VITE_WS_BASE_URL}
# Base publique des liens d'invitation TASSBI7 (ex. https://sabaakingdom.com). Vide = origine courante.
ENV VITE_PUBLIC_BASE_URL=${VITE_PUBLIC_BASE_URL}

RUN npm run build

FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
