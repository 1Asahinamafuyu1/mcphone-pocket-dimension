"""Python 3.10+. Preview by default. Upload to an EXISTING CurseForge project only."""
import argparse, hashlib, json, os, secrets, urllib.request, urllib.error, zipfile
from pathlib import Path

TARGETS = {
    'forge': ('Forge', '1.20.1', 'ff507e8a306acd2006f2299b1c72a132ab8e3d67668ad82d145d70774e169b29'),
    'neoforge': ('NeoForge', '1.21.1', '5d58ff62a23293d0963614734d3d8e6717b96b1624f91d6e616a03113652e7e1'),
}

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None

def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('platform', choices=TARGETS)
    ap.add_argument('--project', type=int, help='Existing Pocket Dimension project ID, not MCphone')
    ap.add_argument('--upload', action='store_true')
    args = ap.parse_args()
    loader, game, expected = TARGETS[args.platform]
    directory = Path(__file__).resolve().parent / f'{loader}-{game}'
    files = list(directory.glob('mcphone-pocket-dimension-*.jar'))
    if len(files) != 1:
        ap.error(f'Expected exactly one mod jar in {directory}')
    data = files[0].read_bytes()
    if hashlib.sha256(data).hexdigest() != expected:
        ap.error('Not the verified 1.4.0 artifact; check platform and SHA-256.')
    filename = f'mcphone-pocket-dimension-1.4.0-{game}-{args.platform}.jar'
    meta = dict(displayName=f'MCphone: Pocket Dimension 1.4.0 | {game} {loader}',
                gameVersionNames=[game, loader, 'Client', 'Server'], releaseType='alpha',
                isMarkedForManualRelease=True, changelogType='markdown',
                changelog='Multiple worlds, a 320 x 320 layered quarry, configurable resource rotation and archive management. **Back up your save. This build has not been play-tested.**',
                relations={'projects':[{'slug':'mcphone','type':'requiredDependency'}]})
    print(filename, expected, 'project:', args.project, json.dumps(meta, indent=2))
    if not args.upload:
        print('Preview only. No requests sent.')
        return
    if not args.project or args.project < 1:
        ap.error('Supply --project with your existing project ID')
    token = os.environ.get('CURSEFORGE_TOKEN')
    if not token:
        ap.error('Set CURSEFORGE_TOKEN in the local environment only')
    if input(f'Type {args.project}/{args.platform} to upload: ') != f'{args.project}/{args.platform}':
        raise SystemExit('Cancelled')
    boundary = secrets.token_hex(24)
    body = (f'--{boundary}\r\nContent-Disposition: form-data; name="metadata"\r\nContent-Type: application/json\r\n\r\n{json.dumps(meta)}\r\n'
            f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{filename}"\r\nContent-Type: application/java-archive\r\n\r\n').encode() + data + f'\r\n--{boundary}--\r\n'.encode()
    req = urllib.request.Request(f'https://minecraft.curseforge.com/api/projects/{args.project}/upload-file', data=body,
            headers={'X-Api-Token':token,'Content-Type':f'multipart/form-data; boundary={boundary}'})
    try:
        with urllib.request.build_opener(NoRedirect).open(req, timeout=120) as response:
            print('Uploaded; check manual release queue. File ID:', json.load(response)['id'])
    except urllib.error.HTTPError as e:
        raise SystemExit(f'HTTP {e.code}. Check your project files before retrying.') from None
    except (OSError, ValueError, KeyError):
        raise SystemExit('Status unknown. Check your project files before retrying.') from None

if __name__ == '__main__':
    main()
