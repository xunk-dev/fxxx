import json
import os
import sys

from google.oauth2 import service_account
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError

PACKAGE = os.environ.get("PLAY_PACKAGE", "com.frameout.app")
SCOPES = ["https://www.googleapis.com/auth/androidpublisher"]


def service():
    info = json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"])
    creds = service_account.Credentials.from_service_account_info(info, scopes=SCOPES)
    return build("androidpublisher", "v3", credentials=creds, cache_discovery=False)


def highest_code(api, edit_id):
    codes = [0]
    bundles = api.edits().bundles().list(packageName=PACKAGE, editId=edit_id).execute()
    codes += [b["versionCode"] for b in bundles.get("bundles", [])]
    tracks = api.edits().tracks().list(packageName=PACKAGE, editId=edit_id).execute()
    for track in tracks.get("tracks", []):
        for release in track.get("releases", []):
            codes += [int(c) for c in release.get("versionCodes", [])]
    return max(codes)


def next_code(floor):
    api = service()
    edit = api.edits().insert(packageName=PACKAGE, body={}).execute()
    try:
        top = highest_code(api, edit["id"])
    finally:
        api.edits().delete(packageName=PACKAGE, editId=edit["id"]).execute()
    print(max(top, floor) + 1)


def dry_run(aab, track, code):
    from googleapiclient.http import MediaFileUpload

    api = service()
    edit = api.edits().insert(packageName=PACKAGE, body={}).execute()
    edit_id = edit["id"]
    try:
        media = MediaFileUpload(aab, mimetype="application/octet-stream", resumable=True)
        uploaded = api.edits().bundles().upload(packageName=PACKAGE, editId=edit_id, media_body=media).execute()
        if int(uploaded["versionCode"]) != int(code):
            raise SystemExit(f"FAIL: uploaded versionCode {uploaded['versionCode']} != expected {code}")
        body = {"track": track, "releases": [{"versionCodes": [str(code)], "status": "completed"}]}
        api.edits().tracks().update(packageName=PACKAGE, editId=edit_id, track=track, body=body).execute()
        api.edits().validate(packageName=PACKAGE, editId=edit_id).execute()
        print(f"OK: Play accepts versionCode {code} on track {track}")
    except HttpError as error:
        raise SystemExit(f"FAIL: Play rejected the bundle: {error}")
    finally:
        try:
            api.edits().delete(packageName=PACKAGE, editId=edit_id).execute()
        except HttpError:
            pass


def main():
    cmd = sys.argv[1]
    if cmd == "next-code":
        next_code(int(sys.argv[2]))
    elif cmd == "dry-run":
        dry_run(sys.argv[2], sys.argv[3], sys.argv[4])
    else:
        raise SystemExit("usage: next-code FLOOR | dry-run AAB TRACK CODE")


main()
