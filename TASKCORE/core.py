import os, json, time, sqlite3, threading, shutil, traceback
from datetime import datetime

class TaskStore:
    def __init__(self, folder):
        os.makedirs(folder,exist_ok=True)
        self.path=os.path.join(folder,"taskcore.sqlite3")
        self.lock=threading.RLock()
        with self.db() as c:
            c.execute("""CREATE TABLE IF NOT EXISTS tasks(
            id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT, name TEXT,
            payload TEXT, interval INTEGER, next_run REAL, enabled INTEGER DEFAULT 1)""")
            c.execute("""CREATE TABLE IF NOT EXISTS history(
            id INTEGER PRIMARY KEY AUTOINCREMENT, task_id INTEGER, ran_at TEXT, result TEXT)""")
    def db(self): return sqlite3.connect(self.path,timeout=20)
    def add(self,kind,name,payload,interval=0):
        with self.lock,self.db() as c:
            c.execute("INSERT INTO tasks(kind,name,payload,interval,next_run,enabled) VALUES(?,?,?,?,?,1)",
                      (kind,name,json.dumps(payload),max(0,int(interval)),time.time()))
    def list(self):
        with self.lock,self.db() as c:
            c.row_factory=sqlite3.Row
            return [dict(x) for x in c.execute("SELECT * FROM tasks ORDER BY id DESC")]
    def due(self):
        with self.lock,self.db() as c:
            c.row_factory=sqlite3.Row
            return [dict(x) for x in c.execute("SELECT * FROM tasks WHERE enabled=1 AND next_run<=?",(time.time(),))]
    def finish(self,t,result):
        interval=int(t["interval"])
        with self.lock,self.db() as c:
            c.execute("UPDATE tasks SET next_run=?,enabled=? WHERE id=?",
                      (time.time()+interval if interval else 0,1 if interval else 0,t["id"]))
            c.execute("INSERT INTO history(task_id,ran_at,result) VALUES(?,?,?)",
                      (t["id"],datetime.now().isoformat(timespec="seconds"),str(result)[:2000]))

class TaskEngine:
    def __init__(self,store,logger):
        self.store,self.logger=store,logger
        self.stop_event=threading.Event()
    def stop(self): self.stop_event.set()
    def run(self):
        self.stop_event.clear()
        while not self.stop_event.is_set():
            for task in self.store.due():
                try: result=self.execute(task)
                except Exception: result=traceback.format_exc()
                self.store.finish(task,result); self.logger(f"{task['name']}: {result}")
            self.stop_event.wait(5)
    def execute(self,t):
        p=json.loads(t["payload"])
        if t["kind"]=="reminder": return "Reminder: "+p.get("message",t["name"])
        if t["kind"]=="file_report":
            path=p["path"]
            return ", ".join(os.listdir(path)[:50])
        if t["kind"]=="copy_file":
            src,dst=p["source"],p["destination"]
            os.makedirs(os.path.dirname(dst) or ".",exist_ok=True)
            shutil.copy2(src,dst); return "File copied."
        return "Unsupported task type: "+t["kind"]

def device_snapshot():
    ram="n/a"; storage="n/a"; battery="Android API bridge pending"
    try:
        for line in open("/proc/meminfo"):
            if line.startswith("MemAvailable:"):
                ram=f"{int(line.split()[1])//1024} MB"; break
    except Exception: pass
    try: storage=f"{shutil.disk_usage(os.path.expanduser('~')).free//(1024**3)} GB"
    except Exception: pass
    return {"battery":battery,"ram":ram,"storage":storage}

def network_snapshot():
    rx=tx=0; state="unknown"
    try:
        for line in open("/proc/net/dev").readlines()[2:]:
            iface,data=line.split(":",1)
            if iface.strip()=="lo": continue
            f=data.split(); rx+=int(f[0]); tx+=int(f[8])
        state="interface counters available"
    except Exception: pass
    return {"state":state,"rx":f"{rx//1024} KB","tx":f"{tx//1024} KB"}
