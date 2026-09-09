#!/usr/bin/env python3
"""사용자 <-> 이음(AI) 대화를 터미널에서 직접 쳐보는 수동 테스트 스크립트.

ieum-spec/shared/04-endpoints.md 1절/3절 그대로: SMS 인증 -> 회원가입 -> PIN 등록 ->
POST /conversations/messages 로 대화. next.kind가 "action"이고 id가 "SELF_AUTH"면
PIN을 자동으로 넣어 이어간다(실제 앱의 M-PIN-AUTH와 같은 역할).

가입 직후 계좌도 하나 자동으로 연결해둔다(GET /accounts/linkable + POST /accounts/link,
3-C절 - 오픈뱅킹은 처음부터 목이다) - 송금 같은 업무를 바로 시험할 수 있게. 계좌 없는
상태를 보고 싶으면 --no-account.

즐겨찾는 수취인도 하나("엄마", 계좌 123456789012 - MockTransferAdapter가 실제로 인식하는
유일한 계좌번호) 자동으로 등록해둔다(POST /favorites) - "엄마한테 5만원" 같은 발화가
수취인 조회까지 성공하게. 건너뛰려면 --no-favorite, 별칭을 바꾸려면 --favorite-alias.

주의: app.sms.bypass-code는 demo 프로파일에서만 "000000"으로 켜져 있다. local은
기본으로 꺼져 있어서 진짜 SOLAPI로 문자가 나간다(ieum-spec/shared/08-scope-and-mocks.md
4절). 그냥 대화만 시험하고 싶으면 서버를 demo 프로파일로 띄우는 걸 권장한다 - 이
스크립트는 어느 쪽이든 동작하도록 인증번호를 직접 입력받는다(demo면 그냥 Enter).

사전 준비:
  1. docker compose up -d
  2. ./gradlew bootRun --args='--spring.profiles.active=demo'   (권장 - 실제 문자 안 나감)
     또는 --spring.profiles.active=local (진짜 SOLAPI로 문자 발송됨 - 본인 번호로 실행)

사용:
  python scripts/chat_test.py
  python scripts/chat_test.py --base-url http://localhost:8080/api/v1 --pin 1234
"""

import argparse
import json
import random
import sys
import time
import urllib.error
import urllib.request

# Windows 콘솔 기본 코드페이지(cp949)는 이 스크립트가 쓰는 한글/기호를 다 표현하지
# 못해 print()가 UnicodeEncodeError로 죽는다 - 표준 출력/에러를 UTF-8로 강제한다.
for _stream in (sys.stdout, sys.stderr):
    if hasattr(_stream, "reconfigure"):
        _stream.reconfigure(encoding="utf-8")

DEFAULT_BASE_URL = "http://localhost:8080/api/v1"


def call(base_url, method, path, body=None, headers=None):
    url = base_url + path
    data = None if body is None else json.dumps(body).encode("utf-8")
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    for key, value in (headers or {}).items():
        req.add_header(key, value)
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            raw = resp.read()
            return resp.status, (json.loads(raw) if raw else {})
    except urllib.error.HTTPError as e:
        raw = e.read()
        try:
            return e.code, json.loads(raw)
        except json.JSONDecodeError:
            return e.code, {"raw": raw.decode("utf-8", "replace")}
    except urllib.error.URLError as e:
        print(f"[!] 서버에 연결할 수 없습니다 ({url}): {e.reason}")
        print("    ./gradlew bootRun --args='--spring.profiles.active=demo' 로 서버부터 띄워주세요.")
        raise SystemExit(1)


def signup(base_url, device_id, phone, name, address, pin):
    """가입 전 구간 -> 회원가입 -> PIN 등록까지 한 번에 하고 access_token을 돌려준다."""
    headers = {"X-Device-Id": device_id}

    print(f"[i] {phone}로 인증번호 발송 요청 중 - demo 프로파일이 아니면 진짜 문자가 나갑니다.")
    status, send_body = call(base_url, "POST", "/auth/sms/send",
                              {"phone_number": phone, "purpose": "signup"}, headers)
    if status != 200:
        print(f"[!] SMS 발송 실패 (HTTP {status}): {send_body}")
        raise SystemExit(1)

    code = input("    인증번호 (demo 프로파일이면 그냥 Enter = 000000): ").strip() or "000000"
    status, verify_body = call(base_url, "POST", "/auth/sms/verify",
                                {"phone_number": phone, "code": code, "purpose": "signup"}, headers)
    if status != 200:
        print(f"[!] SMS 인증 실패 (HTTP {status}): {verify_body}")
        raise SystemExit(1)
    ticket = verify_body["ticket"]

    status, signup_body = call(base_url, "POST", "/auth/signup",
                                {"ticket": ticket, "name": name, "home_address": address}, headers)
    if status != 201:
        print(f"[!] 회원가입 실패 (HTTP {status}): {signup_body}")
        raise SystemExit(1)
    access_token = signup_body["access_token"]
    auth_headers = {**headers, "Authorization": f"Bearer {access_token}"}

    status, pin_body = call(base_url, "POST", "/auth/credentials/pin", {"pin": pin}, auth_headers)
    if status != 201:
        print(f"[!] PIN 등록 실패 (HTTP {status}): {pin_body} - SELF_AUTH가 필요한 업무는 자동 처리가 안 됩니다.")

    print(f"[OK] 가입 완료 - user_id={signup_body['user_id']} name={name} pin={pin}")
    return auth_headers


def link_mock_account(base_url, headers, phone):
    """가입 직후 대표 계좌를 하나 미리 연결해둔다 - ieum-spec/shared/04-endpoints.md 3-C절
    GET /accounts/linkable + POST /accounts/link 그대로다(오픈뱅킹은 처음부터 목이라 실제
    은행 연동은 없다). 계좌가 없어야 재현되는 시나리오(FIN_04_TRANSFER의 "아직 연결된
    계좌가 없네요")를 보고 싶으면 main()에서 이 호출을 건너뛰면 된다."""
    status, linkable = call(base_url, "GET", "/accounts/linkable", None, headers)
    if status != 200 or not linkable.get("accounts"):
        print(f"[!] 연결 가능한 계좌가 없습니다 (HTTP {status}): {linkable}")
        return
    external_id = linkable["accounts"][0]["external_account_id"]

    status, send_body = call(base_url, "POST", "/auth/sms/send",
                              {"phone_number": phone, "purpose": "account_link"}, headers)
    if status != 200:
        print(f"[!] 계좌 연동용 인증번호 발송 실패 (HTTP {status}): {send_body}")
        return
    code = input("    계좌 연동 인증번호 (demo 프로파일이면 그냥 Enter = 000000): ").strip() or "000000"
    status, verify_body = call(base_url, "POST", "/auth/sms/verify",
                                {"phone_number": phone, "code": code, "purpose": "account_link"}, headers)
    if status != 200:
        print(f"[!] 계좌 연동 인증 실패 (HTTP {status}): {verify_body}")
        return

    status, link_body = call(base_url, "POST", "/accounts/link", {
        "ticket": verify_body["ticket"],
        "external_account_ids": [external_id],
        "consents": {"inquiry": True, "transfer": True},
    }, headers)
    if status != 200:
        print(f"[!] 계좌 연결 실패 (HTTP {status}): {link_body}")
        return
    account = link_body["accounts"][0]
    print(f"[OK] 계좌 연결 완료 - {account['bank_name']} {account['account_number_masked']}")


def create_favorite(base_url, headers, alias, account_number):
    """즐겨찾는 수취인을 하나 등록해둔다 - POST /favorites(3-D절). MockTransferAdapter가
    실제로 인식하는 계좌번호는 "123456789012" 하나뿐이라(finance/adapter/MockTransferAdapter의
    DEMO_ACCOUNT_NUMBER) 기본값도 그 번호를 쓴다 - 다른 번호를 넣으면 등록 자체가
    NOT_FOUND로 실패한다."""
    status, body = call(base_url, "POST", "/favorites",
                         {"alias": alias, "bank_code": "004", "account_number": account_number}, headers)
    if status != 201:
        print(f"[!] 즐겨찾기 등록 실패 (HTTP {status}): {body}")
        return
    print(f"[OK] 즐겨찾기 등록 완료 - {alias} ({body.get('bank_name')} {body.get('account_number_masked')})")


def await_ready(base_url, request_id, poll_after_ms):
    while True:
        time.sleep(poll_after_ms / 1000)
        status, body = call(base_url, "GET", f"/conversations/messages/{request_id}")
        if body.get("status") == "processing":
            continue
        return body


def send_turn(base_url, headers, text, poll_after_ms):
    status, accepted = call(base_url, "POST", "/conversations/messages", {"text": text}, headers)
    if status != 202:
        print(f"[!] 발화 접수 실패 (HTTP {status}): {accepted}")
        return None
    return await_ready(base_url, accepted["request_id"], accepted.get("poll_after_ms", poll_after_ms))


def print_turn(body):
    print(f"이음: {body.get('message')}")
    next_ = body.get("next")
    if next_:
        options = next_.get("data", {}).get("options")
        opt_text = f" options={[o['label'] for o in options]}" if options else ""
        print(f"      [next: {next_['kind']}/{next_['id']}{opt_text}]")


def maybe_handle_self_auth(base_url, headers, body, pin, poll_after_ms):
    """next가 SELF_AUTH면 실제 앱이 PIN 시트로 하는 일을 대신해준다 - 대화 흐름이 안 끊기게."""
    next_ = body.get("next")
    if not next_ or next_.get("kind") != "action" or next_.get("id") != "SELF_AUTH":
        return body
    action_progress_id = body.get("context", {}).get("action_progress_id")
    if not action_progress_id:
        return body
    print(f"      (SELF_AUTH 자동 처리 - PIN {pin})")
    status, accepted = call(base_url, "POST", f"/actions/{action_progress_id}/complete",
                             {"method": "PIN", "secret": pin}, headers)
    if status != 202:
        print(f"[!] SELF_AUTH 처리 실패 (HTTP {status}): {accepted}")
        return body
    followup = await_ready(base_url, accepted["request_id"], accepted.get("poll_after_ms", poll_after_ms))
    print_turn(followup)
    return followup


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--base-url", default=DEFAULT_BASE_URL)
    parser.add_argument("--device-id", default=f"dev_chat_test_{random.randint(100000, 999999)}")
    parser.add_argument("--phone", default=f"010{random.randint(10000000, 99999999)}")
    parser.add_argument("--name", default="테스트")
    parser.add_argument("--address", default="경상북도 울진군 울진읍")
    parser.add_argument("--pin", default="1234")
    parser.add_argument("--no-account", action="store_true",
                         help="가입 직후 계좌를 자동으로 연결하지 않는다 (계좌 미연결 상태를 보고 싶을 때)")
    parser.add_argument("--favorite-alias", default="엄마",
                         help="자동으로 등록할 즐겨찾는 수취인의 별칭 (기본: 엄마)")
    parser.add_argument("--no-favorite", action="store_true",
                         help="즐겨찾는 수취인을 자동으로 등록하지 않는다")
    args = parser.parse_args()

    print(f"서버: {args.base_url}  device={args.device_id}  phone={args.phone}")
    headers = signup(args.base_url, args.device_id, args.phone, args.name, args.address, args.pin)
    if not args.no_account:
        link_mock_account(args.base_url, headers, args.phone)
    if not args.no_favorite:
        create_favorite(base_url=args.base_url, headers=headers, alias=args.favorite_alias,
                         account_number="123456789012")

    print("\n대화를 시작하세요 (Ctrl+C 또는 빈 줄로 종료).\n")
    poll_after_ms = 500
    while True:
        try:
            text = input("나: ").strip()
        except (KeyboardInterrupt, EOFError):
            break
        if not text:
            break
        body = send_turn(args.base_url, headers, text, poll_after_ms)
        if body is None:
            continue
        print_turn(body)
        maybe_handle_self_auth(args.base_url, headers, body, args.pin, poll_after_ms)
    print("\n대화 종료.")


if __name__ == "__main__":
    main()
