#!/usr/bin/env python3
"""Data Emulator: sinh Product giả bằng Faker, phục vụ REST và tự bắn webhook khi data thay đổi.

Chạy server:          python emulator.py
Sinh file mẫu xlsx:   python emulator.py --make-xlsx ../samples/products-sample.xlsx

Biến môi trường:
  PORT               cổng HTTP (mặc định 8000)
  CDC_CALLBACK_URL   URL webhook của CDC; để trống thì không bắn callback
  EMIT_INTERVAL_SEC  khoảng cách giữa 2 thay đổi ngẫu nhiên (mặc định 5)
  SEED_COUNT         số product ban đầu (mặc định 20)
"""
import json
import os
import random
import sys
import threading
import time
import uuid
from datetime import datetime, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib import error as urlerror
from urllib import request as urlrequest

from faker import Faker

PORT = int(os.getenv("PORT", "8000"))
CALLBACK_URL = os.getenv("CDC_CALLBACK_URL", "")
EMIT_INTERVAL = float(os.getenv("EMIT_INTERVAL_SEC", "5"))
SEED_COUNT = int(os.getenv("SEED_COUNT", "20"))

CALLBACK_ATTEMPTS = 30      # CDC có thể chưa khởi động xong; thử lại mỗi 2 giây
CALLBACK_RETRY_SEC = 2

fake = Faker()
lock = threading.Lock()
products = {}              # productId -> dict đúng schema đề bài
next_id = [1]

FIELDS = ["productId", "sku", "partnerSKU", "productName", "assetType", "hasSerial",
          "hasExpiration", "color", "size", "description", "isActive", "units", "categories"]


def make_product(pid):
    return {
        "productId": pid,
        "sku": fake.bothify("SKU-????-####").upper(),
        "partnerSKU": fake.bothify("PSKU-########"),
        "productName": fake.catch_phrase(),
        "assetType": random.choice(["Single", "Multiple"]),
        "hasSerial": fake.boolean(),
        "hasExpiration": fake.boolean(),
        "color": fake.color_name(),
        "size": random.choice(["S", "M", "L", "XL", "XXL"]),
        "description": fake.sentence(nb_words=12),
        "isActive": fake.boolean(chance_of_getting_true=80),
        "units": random.sample(["piece", "box", "pack", "carton"], k=random.randint(1, 3)),
        "categories": [
            {"categoryCode": fake.bothify("CAT-###"), "categoryName": fake.word().title()}
            for _ in range(random.randint(1, 2))
        ],
    }


def mutate(product):
    field = random.choice(["productName", "description", "color", "size", "isActive", "units"])
    if field == "productName":
        product[field] = fake.catch_phrase()
    elif field == "description":
        product[field] = fake.sentence(nb_words=12)
    elif field == "color":
        product[field] = fake.color_name()
    elif field == "size":
        product[field] = random.choice(["S", "M", "L", "XL", "XXL"])
    elif field == "isActive":
        product[field] = not product[field]
    elif field == "units":
        product[field] = random.sample(["piece", "box", "pack", "carton"], k=random.randint(1, 3))


def send_callback(event_type, pid):
    if not CALLBACK_URL:
        return
    body = json.dumps({
        "eventId": str(uuid.uuid4()),
        "eventType": event_type,
        "productId": pid,
        "occurredAt": datetime.now(timezone.utc).isoformat(),
    }).encode("utf-8")
    for attempt in range(1, CALLBACK_ATTEMPTS + 1):
        try:
            req = urlrequest.Request(CALLBACK_URL, data=body, method="POST",
                                     headers={"Content-Type": "application/json"})
            with urlrequest.urlopen(req, timeout=5) as resp:
                print(f"[callback] {event_type} productId={pid} -> HTTP {resp.status}", flush=True)
                return
        except (urlerror.URLError, OSError) as ex:
            print(f"[callback] lần {attempt} thất bại ({ex}), thử lại", flush=True)
            time.sleep(CALLBACK_RETRY_SEC)
    print(f"[callback] bỏ cuộc {event_type} productId={pid}", flush=True)


def seed():
    with lock:
        for _ in range(SEED_COUNT):
            pid = next_id[0]
            next_id[0] += 1
            products[pid] = make_product(pid)


def emit_random_change():
    with lock:
        op = random.choices(["CREATED", "UPDATED", "DELETED"], weights=[2, 5, 1])[0]
        if op == "CREATED" or not products:
            op = "CREATED"
            pid = next_id[0]
            next_id[0] += 1
            products[pid] = make_product(pid)
        else:
            pid = random.choice(list(products))
            if op == "UPDATED":
                mutate(products[pid])
            else:
                del products[pid]
    print(f"[change] {op} productId={pid}", flush=True)
    send_callback(op, pid)


def emitter_loop():
    # Chờ CDC và PostgreSQL khởi động, rồi báo CREATED cho toàn bộ seed để CDC đồng bộ ban đầu.
    time.sleep(10)
    with lock:
        seed_ids = list(products)
    for pid in seed_ids:
        send_callback("CREATED", pid)
    while True:
        time.sleep(EMIT_INTERVAL)
        emit_random_change()


class Handler(BaseHTTPRequestHandler):

    def _json(self, status, payload):
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        path = self.path.split("?")[0].rstrip("/")
        if path == "/health":
            return self._json(200, {"status": "UP"})
        if path == "/products":
            with lock:
                return self._json(200, list(products.values()))
        if path.startswith("/products/"):
            try:
                pid = int(path.rsplit("/", 1)[1])
            except ValueError:
                return self._json(400, {"error": "productId không hợp lệ"})
            with lock:
                product = products.get(pid)
            if product is None:
                return self._json(404, {"error": "product không tồn tại"})
            return self._json(200, product)
        return self._json(404, {"error": "đường dẫn không tồn tại"})


def make_xlsx(path, count=20):
    """Sinh file .xlsx mẫu đúng định dạng CDC import, kèm 1 dòng lỗi để minh hoạ báo cáo."""
    from openpyxl import Workbook

    wb = Workbook()
    ws = wb.active
    ws.title = "products"
    ws.append(FIELDS)
    for pid in range(9001, 9001 + count):  # dải id riêng, không trùng product của emulator
        p = make_product(pid)
        ws.append([
            p["productId"], p["sku"], p["partnerSKU"], p["productName"], p["assetType"],
            p["hasSerial"], p["hasExpiration"], p["color"], p["size"], p["description"],
            p["isActive"],
            ";".join(p["units"]),
            ";".join(f'{c["categoryCode"]}|{c["categoryName"]}' for c in p["categories"]),
        ])
    ws.append(["abc", "SKU-LOI", "", "Dòng lỗi có productId sai", "Single",
               False, False, "", "", "", True, "", ""])
    wb.save(path)
    print(f"Đã ghi {count} product hợp lệ + 1 dòng lỗi vào {path}")


if __name__ == "__main__":
    if len(sys.argv) == 3 and sys.argv[1] == "--make-xlsx":
        make_xlsx(sys.argv[2])
        sys.exit(0)

    seed()
    threading.Thread(target=emitter_loop, daemon=True).start()
    print(f"Data Emulator chạy tại cổng {PORT}, callback -> {CALLBACK_URL or '(tắt)'}", flush=True)
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
