import os, threading
from datetime import datetime
from kivy.app import App
from kivy.lang import Builder
from kivy.clock import Clock
from kivy.properties import StringProperty
from core import TaskStore, TaskEngine, device_snapshot, network_snapshot

KV = """
BoxLayout:
    orientation: "vertical"
    padding: "14dp"
    spacing: "9dp"
    canvas.before:
        Color:
            rgba: (.025,.025,.03,1)
        Rectangle:
            pos: self.pos
            size: self.size
    Label:
        text: "[b]TASKCORE[/b]  |  ANDROID AUTOMATION"
        markup: True
        size_hint_y: None
        height: "55dp"
        font_size: "20sp"
        color: (1,.25,.3,1)
    Label:
        text: app.status
        size_hint_y: None
        height: "80dp"
        text_size: self.width, None
        halign: "left"
        color: (.85,.85,.88,1)
    Button:
        text: "START TASK ENGINE"
        size_hint_y: None
        height: "48dp"
        background_normal: ""
        background_color: (.55,.04,.09,1)
        on_release: app.start_engine()
    Button:
        text: "STOP TASK ENGINE"
        size_hint_y: None
        height: "48dp"
        background_normal: ""
        background_color: (.25,.08,.09,1)
        on_release: app.stop_engine()
    Button:
        text: "ADD 15-MINUTE REMINDER"
        size_hint_y: None
        height: "48dp"
        background_normal: ""
        background_color: (.32,.07,.10,1)
        on_release: app.add_reminder()
    Button:
        text: "REFRESH DEVICE / NETWORK"
        size_hint_y: None
        height: "48dp"
        background_normal: ""
        background_color: (.18,.12,.14,1)
        on_release: app.refresh()
    Button:
        text: "SHOW TASKS"
        size_hint_y: None
        height: "48dp"
        background_normal: ""
        background_color: (.18,.12,.14,1)
        on_release: app.show_tasks()
    TextInput:
        text: app.log_text
        readonly: True
        multiline: True
        background_color: (.07,.07,.08,1)
        foreground_color: (.92,.92,.92,1)
"""

class TaskCoreApp(App):
    status=StringProperty("Ready. Add tasks and start the engine.")
    log_text=StringProperty("TASKCORE initialized.\n")
    def build(self):
        self.store=TaskStore(self.user_data_dir)
        self.engine=TaskEngine(self.store,self.log)
        self.running=False
        Clock.schedule_interval(lambda dt:self.refresh(),30)
        return Builder.load_string(KV)
    def log(self,msg):
        stamp=datetime.now().strftime("%H:%M:%S")
        self.log_text=(self.log_text+f"[{stamp}] {msg}\n")[-10000:]
    def start_engine(self):
        if self.running:
            self.log("Engine already running."); return
        self.running=True
        self.thread=threading.Thread(target=self.engine.run,args=(),daemon=True)
        self.thread.start()
        self.status="Engine running while Android keeps the app process alive. This build does not yet promise 24/7 execution."
        self.log("Task engine started.")
    def stop_engine(self):
        self.engine.stop(); self.running=False
        self.status="Stop requested."; self.log("Engine stop requested.")
    def add_reminder(self):
        self.store.add("reminder","Sample reminder",{"message":"Check your TASKCORE tasks."},900)
        self.log("Reminder added: every 15 minutes.")
    def refresh(self):
        d=device_snapshot(); n=network_snapshot()
        self.status=f"Battery: {d['battery']} | RAM available: {d['ram']}\nFree storage: {d['storage']}\nNetwork: {n['state']} | RX {n['rx']} | TX {n['tx']}"
    def show_tasks(self):
        rows=self.store.list()
        if not rows:self.log("No tasks configured.")
        for r in rows:self.log(f"#{r['id']} {r['name']} [{r['kind']}] enabled={r['enabled']}")
    def on_stop(self):
        self.engine.stop()

if __name__=="__main__":
    TaskCoreApp().run()
