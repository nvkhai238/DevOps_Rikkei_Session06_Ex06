# Ex06 - Đóng gói Hệ thống, Bảo mật Port và Vận hành Tự động

Thư mục `ex06/` là gốc monorepo của toàn bộ hệ thống ngân hàng. Chỉ cần một lệnh `./run.sh` để build và chạy.

```
ex06/
├── docker-compose.yml        # compose tổng, build/run cả hệ thống
├── run.sh                    # khởi chạy một chạm
├── banking-gateway.postman_collection.json
├── account-service/          # Spring Boot + Dockerfile
├── transaction-service/      # Spring Boot + Dockerfile
└── api-gateway/              # Spring Cloud Gateway + Dockerfile
```

[.gitignore](.gitignore) ở gốc loại `build/`, `.gradle/`, `target/` và file IDE của mọi service, nên repo chỉ chứa mã nguồn. Jar được build bên trong Dockerfile multi-stage, máy vận hành chỉ cần Docker.

## Bảo mật port

Trong [docker-compose.yml](docker-compose.yml), `core-db`, `account-service` và `transaction-service` không còn mục `ports`. Duy nhất `api-gateway` publish `"80:8080"`. Các service còn lại chỉ gọi được bên trong `banking-network`, qua tên container.

```mermaid
flowchart LR
  C["Client / Internet"] -- ":80" --> G
  C -. "8080, 8081, 5432 bị chặn" .-x net
  subgraph net["banking-network (nội bộ)"]
    G["api-gateway :8080"]
    A["account-service :8080"]
    T["transaction-service :8080"]
    D[("core-db :5432")]
    G --> A & T
    T --> A
    A & T --> D
  end
  D --- V[("volume pg-data")]
  classDef g fill:#f1f5f9,stroke:#475569,color:#0f172a
  class C,G,A,T,D,V g
  style net fill:#e2e8f0,stroke:#475569,color:#0f172a
```

## Luồng khởi động bằng healthcheck

| Service | Healthcheck | Chờ |
|---|---|---|
| `core-db` | `pg_isready -h 127.0.0.1` (qua TCP) | - |
| `account-service` | `wget /actuator/health` có `"status":"UP"` (bao gồm kết nối DB) | `core-db: service_healthy` |
| `transaction-service` | như trên | `core-db: service_healthy` |
| `api-gateway` | như trên | `account-service` và `transaction-service`: `service_healthy` |

```mermaid
flowchart LR
  D["core-db<br/>healthy"] --> A["account-service<br/>healthy"]
  D --> T["transaction-service<br/>healthy"]
  A --> G["api-gateway<br/>healthy"]
  T --> G
  classDef g fill:#f1f5f9,stroke:#475569,color:#0f172a
  class D,A,T,G g
```

Biến DB và cấu hình healthcheck Spring được khai báo một lần bằng YAML anchor (`x-spring-db`, `x-actuator-healthcheck`), các service dùng lại bằng `<<: *spring-db` và `healthcheck: *actuator-healthcheck`. `start_period: 20s` cho JVM thời gian khởi động trước khi các lần check thất bại được tính.

## run.sh

```bash
docker compose down --remove-orphans                 # dọn container cũ (giữ volume pg-data)
docker compose up -d --build --quiet-build --wait    # build lại image mới nhất, chạy ngầm
docker compose ps
```

`--wait` chỉ trả về khi mọi service đã `healthy`, và trả mã lỗi nếu có service không đạt. Nhờ đó script dùng được trong CI hay cron.

## Chạy

```bash
chmod +x run.sh
./run.sh
docker run --rm --network host -v "$PWD":/etc/newman postman/newman:alpine run banking-gateway.postman_collection.json
```

## Kết quả

Chạy trong container Ubuntu 24.04 (Docker 29). Log: [run-output.txt](run-output.txt).

### ./run.sh và thứ tự healthy

![run_healthy](run_healthy.png)

- `core-db` `Healthy`, sau đó `account-service` và `transaction-service` mới `Starting`. Khi cả hai `Healthy`, `api-gateway` mới `Starting`.
- Kết thúc: 4 container `(healthy)`, `RestartCount = 0` cho tất cả (không service nào lỗi rồi restart).
- `docker compose ps`: chỉ `api-gateway` có `0.0.0.0:80->8080/tcp`; các service khác chỉ có cổng nội bộ `8080/tcp`, `5432/tcp`.
- `nmap localhost`: `80 open`; `8080`, `8081`, `5432` `closed`.

### Quét port từ một máy khác (client bên ngoài)

Một container riêng trên host (`external-client`) quét máy chạy hệ thống:

![port_scan](port_scan.png)

Chỉ `80/tcp open`. Gọi API qua cổng 80 trả `HTTP 200`; gọi thẳng `:8080` và `:8081` bị từ chối kết nối (curl exit 7).

### Luồng API qua Gateway

![postman_gateway_flow](postman_gateway_flow.png)

Collection [banking-gateway.postman_collection.json](banking-gateway.postman_collection.json) chạy toàn bộ qua `http://localhost`: tạo 2 tài khoản, truy vấn, chuyển khoản (201), chuyển từ tài khoản không tồn tại (404), kiểm tra số dư sau chuyển (`3500000`) và lịch sử giao dịch. 9/9 assertion đạt.
