import json
import os
import sys
import time

import httplib2
from google.oauth2 import service_account
from google_auth_httplib2 import AuthorizedHttp
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError
from googleapiclient.http import MediaFileUpload, build_http

PACKAGE = os.environ.get("PLAY_PACKAGE", "com.frameout.app")
SCOPES = ["https://www.googleapis.com/auth/androidpublisher"]
TIMEOUT_SECONDS = 600
CHUNK_BYTES = 8 * 1024 * 1024
RETRIES = 5
CHUNK_FAILURES = 8
ATTEMPTS = 3
TRANSIENT = (OSError, httplib2.HttpLib2Error)


def service():
    info = json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"])
    creds = service_account.Credentials.from_service_account_info(info, scopes=SCOPES)
    http = build_http()
    http.timeout = TIMEOUT_SECONDS
    return build("androidpublisher", "v3", http=AuthorizedHttp(creds, http=http), cache_discovery=False)


def run(request):
    return request.execute(num_retries=RETRIES)


def is_transient(error):
    if isinstance(error, HttpError):
        return error.resp.status == 429 or error.resp.status >= 500
    return isinstance(error, TRANSIENT)


def backoff(count):
    time.sleep(min(2 ** count, 60))


def open_edit(api):
    return run(api.edits().insert(packageName=PACKAGE, body={}))["id"]


def drop_edit(api, edit_id):
    try:
        run(api.edits().delete(packageName=PACKAGE, editId=edit_id))
    except (HttpError, *TRANSIENT) as error:
        print(f"WARN: could not delete edit {edit_id}: {error}", file=sys.stderr)


def highest_code(api, edit_id):
    codes = [0]
    bundles = run(api.edits().bundles().list(packageName=PACKAGE, editId=edit_id))
    codes += [b["versionCode"] for b in bundles.get("bundles", [])]
    tracks = run(api.edits().tracks().list(packageName=PACKAGE, editId=edit_id))
    for track in tracks.get("tracks", []):
        for release in track.get("releases", []):
            codes += [int(c) for c in release.get("versionCodes", [])]
    return max(codes)


def next_code(floor):
    api = service()
    edit_id = open_edit(api)
    try:
        top = highest_code(api, edit_id)
    finally:
        drop_edit(api, edit_id)
    print(max(top, floor) + 1)


def upload_bundle(api, edit_id, aab):
    media = MediaFileUpload(aab, mimetype="application/octet-stream", chunksize=CHUNK_BYTES, resumable=True)
    request = api.edits().bundles().upload(packageName=PACKAGE, editId=edit_id, media_body=media)
    response, failures = None, 0
    while response is None:
        try:
            status, response = request.next_chunk(num_retries=RETRIES)
        except (HttpError, *TRANSIENT) as error:
            failures += 1
            if not is_transient(error) or failures > CHUNK_FAILURES:
                raise
            print(f"RETRY {failures}/{CHUNK_FAILURES}: upload interrupted: {error}", flush=True)
            backoff(failures)
            continue
        if status:
            failures = 0
            print(f"Uploaded {int(status.progress() * 100)}%", flush=True)
    return response


def stage(api, edit_id, aab, track, code):
    uploaded = upload_bundle(api, edit_id, aab)
    if int(uploaded["versionCode"]) != code:
        raise SystemExit(f"FAIL: uploaded versionCode {uploaded['versionCode']} != expected {code}")
    body = {"track": track, "releases": [{"versionCodes": [str(code)], "status": "completed"}]}
    run(api.edits().tracks().update(packageName=PACKAGE, editId=edit_id, track=track, body=body))
    run(api.edits().validate(packageName=PACKAGE, editId=edit_id))


def is_released(api, track, code):
    edit_id = open_edit(api)
    try:
        found = run(api.edits().tracks().get(packageName=PACKAGE, editId=edit_id, track=track))
    finally:
        drop_edit(api, edit_id)
    return any(str(code) in r.get("versionCodes", []) for r in found.get("releases", []))


def attempt(api, aab, track, code, commit):
    edit_id = open_edit(api)
    committing = False
    try:
        stage(api, edit_id, aab, track, code)
        if commit:
            committing = True
            api.edits().commit(packageName=PACKAGE, editId=edit_id).execute()
    except (HttpError, *TRANSIENT) as error:
        if committing:
            backoff(5)
            if is_released(api, track, code):
                return
        else:
            drop_edit(api, edit_id)
        raise error
    if not commit:
        drop_edit(api, edit_id)


def release(aab, track, code, commit):
    api = service()
    for number in range(1, ATTEMPTS + 1):
        try:
            attempt(api, aab, track, code, commit)
            break
        except (HttpError, *TRANSIENT) as error:
            if not is_transient(error) or number == ATTEMPTS:
                raise SystemExit(f"FAIL: Play release failed: {error}")
            print(f"RETRY {number}/{ATTEMPTS}: starting a new edit: {error}", flush=True)
            backoff(number + 3)
    verb = "published" if commit else "accepts"
    print(f"OK: Play {verb} versionCode {code} on track {track}")


def main(argv):
    if len(argv) == 2 and argv[0] == "next-code":
        next_code(int(argv[1]))
    elif len(argv) == 4 and argv[0] in ("dry-run", "publish"):
        release(argv[1], argv[2], int(argv[3]), argv[0] == "publish")
    else:
        raise SystemExit("usage: next-code FLOOR | dry-run AAB TRACK CODE | publish AAB TRACK CODE")


if __name__ == "__main__":
    main(sys.argv[1:])
