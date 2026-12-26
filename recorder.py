from flask import Flask, request, jsonify, send_from_directory
from pathlib import Path
import subprocess, time

app = Flask(__name__)
OUT = Path.home() / 'storage/shared/NOIRE_RECORDINGS'
OUT.mkdir(parents=True, exist_ok=True)
proc = None
current = None

@app.after_request
def cors(r):
    r.headers['Access-Control-Allow-Origin'] = '*'
    r.headers['Access-Control-Allow-Headers'] = 'Content-Type'
    r.headers['Access-Control-Allow-Methods'] = 'GET,POST,OPTIONS'
    return r

@app.route('/record/start', methods=['POST', 'OPTIONS'])
def start():
    global proc, current
    if request.method == 'OPTIONS':
        return ('', 204)
    if proc and proc.poll() is None:
        return jsonify(error='Snimanje je već u toku'), 409
    data = request.get_json(force=True)
    url = data.get('url')
    if not url:
        return jsonify(error='Nema URL strima'), 400
    name = ''.join(c for c in data.get('name', 'radio') if c.isalnum() or c in ' -_')[:40].strip() or 'radio'
    current = OUT / (name + '_' + time.strftime('%Y%m%d_%H%M%S') + '.m4a')
    proc = subprocess.Popen(
        ['ffmpeg', '-y', '-i', url, '-vn', '-c:a', 'aac', '-b:a', '128k', str(current)],
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL
    )
    return jsonify(file=str(current), name=current.name)

@app.route('/record/stop', methods=['POST', 'OPTIONS'])
def stop():
    global proc, current
    if request.method == 'OPTIONS':
        return ('', 204)
    if not proc or proc.poll() is not None:
        return jsonify(error='Nema aktivnog snimanja'), 400
    proc.terminate()
    try:
        proc.wait(timeout=10)
    except subprocess.TimeoutExpired:
        proc.kill()
    f = current
    proc = None
    current = None
    return jsonify(file=str(f), name=f.name, size=f.stat().st_size if f.exists() else 0)

@app.route('/recordings')
def recordings():
    files = sorted(OUT.glob('*.m4a'), key=lambda p: p.stat().st_mtime, reverse=True)
    return jsonify([{'name': p.name, 'size': p.stat().st_size, 'url': '/recordings/' + p.name} for p in files])

@app.route('/recordings/<path:name>')
def get_recording(name):
    return send_from_directory(OUT, name, as_attachment=True)

if __name__ == '__main__':
    app.run(host='127.0.0.1', port=5000, threaded=True)
