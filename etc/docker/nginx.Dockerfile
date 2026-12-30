FROM nginx/nginx-unprivileged:1.31-alpine@sha256:7ed6972cf804e680256d3dabe6e60e74eb47ea5ca385e9bb82e49d534cc9d6c5

COPY etc/docker/config/nginx/nginx.conf /etc/nginx/conf.d/default.conf

COPY apps/ui/target/dist/mra/browser/ /usr/share/nginx/html/

EXPOSE 8080

ENTRYPOINT ["nginx", "-g", "daemon off;"]