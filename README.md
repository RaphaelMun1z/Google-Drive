# Google Drive

Aplicação de armazenamento e compartilhamento de arquivos com frontend React, backend Spring Boot e MongoDB.

## Iniciar com Docker

1. Crie o arquivo de ambiente do backend:

   ```bash
   cp spring-google-drive/.env.example spring-google-drive/.env
   ```

2. Preencha as credenciais do Cloudinary no arquivo `.env` e inicie os serviços:

   ```bash
   docker compose up --build
   ```

A aplicação ficará disponível em http://localhost:3000. A API estará em http://localhost:8080.

Para executar em segundo plano, use `docker compose up --build -d`. Para parar os serviços, use `docker compose down`.
