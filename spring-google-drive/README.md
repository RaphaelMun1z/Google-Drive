# Drive Backend

Backend Spring Boot para armazenamento e compartilhamento de arquivos em arquitetura cliente/servidor.

## Inicialização

```bash
docker compose up -d
./mvnw spring-boot:run
```

Configure as variáveis de ambiente com base no arquivo `.env.example`.

## Endpoints

- `POST /api/auth/registro`
- `POST /api/auth/login`
- `POST /api/arquivos/upload`
- `GET /api/arquivos`
- `GET /api/arquivos/compartilhados`
- `GET /api/arquivos/{id}/download`
- `GET /api/arquivos/{id}/preview`
- `PUT /api/arquivos/{id}`
- `DELETE /api/arquivos/{id}`
- `POST /api/arquivos/{id}/compartilhar`
- `POST /api/pastas`
- `GET /api/pastas`
- `PUT /api/pastas/{id}`
- `DELETE /api/pastas/{id}`

## Preview autenticado

O preview exige `Authorization: Bearer {token}` e mantém a autorização do proprietário ou de compartilhamentos `READ`/`EDIT`.

Preview completo:

```http
GET /api/arquivos/{id}/preview
Authorization: Bearer {token}
```

Preview parcial:

```http
GET /api/arquivos/{id}/preview
Authorization: Bearer {token}
Range: bytes=0-999999
```

Respostas `200` e `206` retornam conteúdo binário em streaming, `Content-Type`, `Content-Disposition: inline`, `Accept-Ranges` e os headers de faixa/cache disponíveis. `401`, `403`, `404` e `416` representam, respectivamente, autenticação ausente/inválida, falta de acesso, arquivo inexistente e faixa inválida. O endpoint aceita imagens, PDFs, textos, áudios, vídeos e binários; o download existente continua usando `attachment`.

O frontend pode consumir o endpoint com Axios e `responseType: "blob"`. Para mídia muito grande, elementos HTML com `src` nativo não recebem o JWT automaticamente; não use token na URL. Nesse caso, mantenha o fluxo autenticado via cliente HTTP ou adote uma estratégia de sessão/token curto analisada separadamente.

Não há endpoint de thumbnail: os uploads atuais usam `resource_type: raw`, e gerar miniaturas retroativamente poderia quebrar registros existentes. O frontend deve usar um ícone de fallback quando necessário.
