"""Test only: Gemini වෙනුවට. ආපු හැම request එකක්ම /tmp/gemini.log එකට ලියනවා."""
import json, time, http.server
READ = {"Können Sie morgen": "හෙට උදේ 8ට එන්න පුළුවන්ද? Lukas අසනීපයි.", "Vielen Dank": "ගොඩක් ස්තූතියි! 8:30 හරි.",
        "Ja, ich kann": "ඔව්, මට එන්න පුළුවන්, හැබැයි 8:30ට තමයි. ඒක ඔබට හරිද?", "Klar, ich": "අනිවා, මම එනවා, හැබැයි 8:30ට. ඒක ඔයාට හරිද?"}
class H(http.server.BaseHTTPRequestHandler):
    def do_POST(s):
        b = json.loads(s.rfile.read(int(s.headers['Content-Length'])))
        sys = b['system_instruction']['parts'][0]['text']; msg = b['contents'][0]['parts'][0]['text']
        open('/tmp/gemini.log', 'a').write(json.dumps({'path': s.path, 'key': s.headers['x-goog-api-key'], 'msg': msg, 'sys': sys[:200]}, ensure_ascii=False) + '\n')
        code = 200
        if '3.5' in s.path: time.sleep(15)   # පළවෙනි model එක හිරවෙලා: දෙවෙනි එකෙන් උත්තරේ එන්න ඕන
        if '3.1' in s.path and 'Guten Morgen' in msg: code = 429
        if 'reply into German' in sys:
            t = 'Ja, ich kann kommen, aber erst um 8:30 Uhr. Passt Ihnen das?' if 'with Sie' in sys else 'Klar, ich komme, aber erst um 8:30 Uhr. Passt dir das?'
        elif 'reply into Turkish' in sys: t = 'Evet, 8:30 gibi gelebilirim.'
        elif 'everyday Ukrainian' in sys: t = 'Так, я можу прийти о 8:30.'
        else:
            t = next((v for k, v in READ.items() if k in msg), 'Good morning')
        out = json.dumps({'candidates': [{'finishReason': 'STOP', 'content': {'parts': [{'text': t}]}}]} if code == 200 else {'error': {'code': 429}}).encode()
        s.send_response(code); s.send_header('Content-Length', str(len(out))); s.end_headers(); s.wfile.write(out)
    def log_message(s, *a): pass
http.server.ThreadingHTTPServer(('0.0.0.0', 8099), H).serve_forever()
