#!/usr/bin/env python3
"""Добавляет bootstrap-администратора в существующий .env.docker без изменения секретов БД/JWT."""
from pathlib import Path
import secrets
import sys

root = Path(__file__).resolve().parents[1]
env = root / '.env.docker'
if not env.exists():
    print('Не найден backend/.env.docker. Используйте существующий файл от предыдущего запуска Docker.')
    sys.exit(1)

text = env.read_text(encoding='utf-8')
keys = {line.split('=', 1)[0] for line in text.splitlines() if '=' in line and not line.startswith('#')}
if 'BOOTSTRAP_ADMIN_EMAIL' in keys or 'BOOTSTRAP_ADMIN_PASSWORD' in keys:
    print('Bootstrap-настройки уже присутствуют. Существующие значения не изменены.')
    print('Если ADMIN уже есть в базе, bootstrap нового администратора не создаёт.')
    sys.exit(0)

email = 'admin@shinomontazh.local'
password = 'Adm1!' + secrets.token_urlsafe(24)
with env.open('a', encoding='utf-8') as f:
    f.write(f'\nBOOTSTRAP_ADMIN_EMAIL={email}\nBOOTSTRAP_ADMIN_PASSWORD={password}\n')
env.chmod(0o600)
print('Bootstrap-настройки добавлены в backend/.env.docker')
print('Логин администратора:', email)
print('Временный пароль:', password)
print('Сохраните пароль в надёжном месте; после первого входа система потребует смену.')
print('Если в базе уже существует ADMIN, новая учётная запись не создастся.')
