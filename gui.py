#!/usr/bin/env python3
"""Window for voiceover.py: pick a folder of manga pages and get a narrated video."""

import asyncio
import os
import queue
import re
import subprocess
import sys
import threading
import tkinter as tk
from pathlib import Path
from tkinter import filedialog, messagebox, ttk

HERE = Path(__file__).resolve().parent
LANGUAGES = {
    "English": "en", "Japanese": "ja", "Chinese": "zh", "Korean": "ko", "Spanish": "es",
    "French": "fr", "German": "de", "Italian": "it", "Portuguese (Brazil)": "pt-BR",
    "Portuguese (Portugal)": "pt-PT", "Russian": "ru", "Ukrainian": "uk", "Polish": "pl",
    "Dutch": "nl", "Turkish": "tr", "Arabic": "ar", "Hindi": "hi", "Indonesian": "id",
    "Vietnamese": "vi", "Thai": "th", "Greek": "el", "Czech": "cs", "Swedish": "sv",
    "Romanian": "ro", "Hungarian": "hu", "Finnish": "fi", "Danish": "da", "Norwegian": "nb",
}
SAME = "Same as narration"
AUTOMATIC = "Automatic (best match)"
SHAPES = {"Landscape 1920x1080": "1920x1080", "Vertical 1080x1920": "1080x1920", "Square 1080x1080": "1080x1080"}


class App(tk.Tk):
    def __init__(self):
        super().__init__()
        self.title("Manga Voiceover")
        self.minsize(640, 620)
        if sys.platform.startswith("linux"):
            ttk.Style(self).theme_use("clam")

        self.process = None
        self.stopping = False
        self.events = queue.Queue()
        self.voices = []
        self.video = None
        self.total = 0

        self.folder = tk.StringVar()
        self.lang = tk.StringVar(value="English")
        self.page_lang = tk.StringVar(value=SAME)
        self.voice = tk.StringVar(value=AUTOMATIC)
        self.speed = tk.IntVar(value=0)
        self.direction = tk.StringVar(value="rtl")
        self.shape = tk.StringVar(value=next(iter(SHAPES)))
        self.overwrite = tk.BooleanVar(value=False)
        self.status = tk.StringVar(value="Choose a folder with pages or paste a web address, then press Create video.")

        self.build()
        self.protocol("WM_DELETE_WINDOW", self.close)
        threading.Thread(target=self.load_voices, daemon=True).start()
        self.after(100, self.poll)

    def build(self):
        pad = {"padx": 8, "pady": 5}
        form = ttk.Frame(self, padding=12)
        form.pack(fill="x")
        form.columnconfigure(1, weight=1)

        ttk.Label(form, text="Folder or web address").grid(row=0, column=0, sticky="w", **pad)
        ttk.Entry(form, textvariable=self.folder).grid(row=0, column=1, sticky="ew", **pad)
        ttk.Button(form, text="Folder…", command=self.browse).grid(row=0, column=2, **pad)
        ttk.Button(form, text="Saved web page…", command=self.browse_saved).grid(row=0, column=3, **pad)

        ttk.Label(form, text="Narration language").grid(row=1, column=0, sticky="w", **pad)
        lang = ttk.Combobox(form, textvariable=self.lang, values=list(LANGUAGES), state="readonly")
        lang.grid(row=1, column=1, columnspan=3, sticky="ew", **pad)
        lang.bind("<<ComboboxSelected>>", lambda _: self.fill_voices())

        ttk.Label(form, text="Language on the pages").grid(row=2, column=0, sticky="w", **pad)
        ttk.Combobox(
            form, textvariable=self.page_lang, values=[SAME, *LANGUAGES], state="readonly"
        ).grid(row=2, column=1, columnspan=3, sticky="ew", **pad)

        ttk.Label(form, text="Voice").grid(row=3, column=0, sticky="w", **pad)
        self.voice_box = ttk.Combobox(form, textvariable=self.voice, values=[AUTOMATIC], state="readonly")
        self.voice_box.grid(row=3, column=1, columnspan=3, sticky="ew", **pad)

        ttk.Label(form, text="Speaking speed").grid(row=4, column=0, sticky="w", **pad)
        speed = ttk.Frame(form)
        speed.grid(row=4, column=1, columnspan=3, sticky="ew", **pad)
        speed.columnconfigure(0, weight=1)
        ttk.Scale(
            speed, from_=-50, to=50, variable=self.speed,
            command=lambda value: self.speed.set(round(float(value) / 5) * 5),
        ).grid(row=0, column=0, sticky="ew")
        self.speed_label = ttk.Label(speed, width=8, anchor="e")
        self.speed_label.grid(row=0, column=1)
        self.speed.trace_add("write", lambda *_: self.show_speed())
        self.show_speed()

        ttk.Label(form, text="Reading direction").grid(row=5, column=0, sticky="w", **pad)
        direction = ttk.Frame(form)
        direction.grid(row=5, column=1, columnspan=3, sticky="w", **pad)
        ttk.Radiobutton(direction, text="Right to left (manga)", variable=self.direction, value="rtl").pack(side="left")
        ttk.Radiobutton(direction, text="Left to right", variable=self.direction, value="ltr").pack(side="left", padx=12)

        ttk.Label(form, text="Video shape").grid(row=6, column=0, sticky="w", **pad)
        ttk.Combobox(
            form, textvariable=self.shape, values=list(SHAPES), state="readonly"
        ).grid(row=6, column=1, columnspan=3, sticky="ew", **pad)

        ttk.Checkbutton(
            form, text="Start over: read every page and record every voice again", variable=self.overwrite
        ).grid(row=7, column=1, columnspan=3, sticky="w", **pad)

        buttons = ttk.Frame(self, padding=(12, 0))
        buttons.pack(fill="x")
        self.start_button = ttk.Button(buttons, text="Create video", command=self.start)
        self.start_button.pack(side="left", padx=8)
        self.stop_button = ttk.Button(buttons, text="Stop", command=self.stop, state="disabled")
        self.stop_button.pack(side="left")
        self.play_button = ttk.Button(buttons, text="Play video", command=lambda: open_path(self.video), state="disabled")
        self.play_button.pack(side="right", padx=8)
        self.folder_button = ttk.Button(
            buttons, text="Open output folder", command=lambda: open_path(self.video.parent), state="disabled"
        )
        self.folder_button.pack(side="right")

        self.progress = ttk.Progressbar(self, mode="determinate")
        self.progress.pack(fill="x", padx=20, pady=(12, 4))
        ttk.Label(self, textvariable=self.status, anchor="w").pack(fill="x", padx=20)

        log = ttk.Frame(self, padding=(20, 8, 20, 16))
        log.pack(fill="both", expand=True)
        scroll = ttk.Scrollbar(log)
        scroll.pack(side="right", fill="y")
        self.log = tk.Text(log, height=10, state="disabled", wrap="word", yscrollcommand=scroll.set)
        self.log.pack(fill="both", expand=True)
        scroll.config(command=self.log.yview)

    def show_speed(self):
        value = self.speed.get()
        self.speed_label.config(text="normal" if value == 0 else f"{value:+d}%")

    def browse(self):
        chosen = filedialog.askdirectory(title="Folder with the manga pages")
        if chosen:
            self.folder.set(chosen)

    def browse_saved(self):
        chosen = filedialog.askopenfilename(
            title='Page saved from a browser as "Webpage, complete"',
            filetypes=[("Saved web page", "*.html *.htm")],
        )
        if chosen:
            self.folder.set(chosen)

    def source(self) -> list[str] | None:
        """Command-line arguments for what the user entered, or None if it is not usable."""
        entered = self.folder.get().strip().strip('"')
        if re.match(r"https?://\S+$", entered):
            return ["--url", entered]
        if entered and Path(entered).is_file() and Path(entered).suffix.lower() in (".html", ".htm"):
            return ["--saved-page", entered]
        if entered and Path(entered).is_dir():
            return [entered]
        return None

    def load_voices(self):
        try:
            import edge_tts

            self.events.put(("voices", asyncio.run(edge_tts.list_voices())))
        except Exception:
            pass  # offline: the automatic choice still works once the connection is back

    def fill_voices(self):
        code = LANGUAGES[self.lang.get()].lower()
        names = sorted(
            f"{v['ShortName']}  ({v['Gender']})" for v in self.voices
            if v["Locale"].lower() == code or v["Locale"].lower().split("-")[0] == code
        )
        self.voice_box.config(values=[AUTOMATIC, *names])
        self.voice.set(AUTOMATIC)

    def command(self) -> list[str]:
        command = [
            sys.executable, "-u", str(HERE / "voiceover.py"), *self.source(),
            "--lang", LANGUAGES[self.lang.get()],
            f"--rate={self.speed.get():+d}%",
            "--size", SHAPES[self.shape.get()],
        ]
        if self.page_lang.get() != SAME:
            command += ["--page-lang", LANGUAGES[self.page_lang.get()]]
        if self.voice.get() != AUTOMATIC:
            command += ["--voice", self.voice.get().split()[0]]
        if self.direction.get() == "ltr":
            command.append("--left-to-right")
        if self.overwrite.get():
            command.append("--overwrite")
        return command

    def start(self):
        if not self.source():
            messagebox.showwarning(
                "Manga Voiceover",
                "Please choose the folder that contains your pages, paste the web address of a manga, "
                "or choose a web page saved from your browser.",
            )
            return
        self.video = None
        self.total = 0
        self.stopping = False
        self.progress.config(value=0, maximum=1)
        self.log.config(state="normal")
        self.log.delete("1.0", "end")
        self.log.config(state="disabled")
        self.status.set("Starting… (the first run downloads the page-reading model, about 100 MB)")
        for button, state in ((self.start_button, "disabled"), (self.stop_button, "normal"),
                              (self.play_button, "disabled"), (self.folder_button, "disabled")):
            button.config(state=state)

        self.process = subprocess.Popen(
            self.command(), stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            text=True, encoding="utf-8", errors="replace",
            env={**os.environ, "PYTHONIOENCODING": "utf-8", "PYTHONUTF8": "1"},
            creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
        )
        threading.Thread(target=self.watch, args=(self.process,), daemon=True).start()

    def watch(self, process):
        for line in process.stdout:
            self.events.put(("line", line.rstrip("\n")))
        self.events.put(("done", process.wait()))

    def stop(self):
        if self.process and self.process.poll() is None:
            self.stopping = True
            self.process.terminate()

    def poll(self):
        try:
            while True:
                kind, value = self.events.get_nowait()
                if kind == "voices":
                    self.voices = value
                    self.fill_voices()
                elif kind == "line":
                    self.on_line(value)
                else:
                    self.on_done(value)
        except queue.Empty:
            pass
        self.after(100, self.poll)

    def on_line(self, line: str):
        self.log.config(state="normal")
        self.log.insert("end", line + "\n")
        self.log.see("end")
        self.log.config(state="disabled")

        count = re.match(r"(\d+) images", line)
        if count:
            # Every page is voiced once and then added to the video once.
            self.total = int(count.group(1))
            self.progress.config(maximum=2 * self.total)
            self.status.set(f"Reading and voicing {self.total} pages…")
        elif line.startswith("Download"):
            self.status.set(line)
        elif line.startswith("Video: "):
            self.video = Path(line[len("Video: "):])
        elif line.startswith("  video: "):
            self.progress.config(value=self.progress["value"] + 1)
            self.status.set("Building the video:" + line[len("  video:"):])
        elif line.startswith("  "):
            self.progress.config(value=self.progress["value"] + 1)
            self.status.set(line.strip())

    def on_done(self, code: int):
        self.process = None
        self.start_button.config(state="normal")
        self.stop_button.config(state="disabled")
        if code == 0 and self.video:
            self.progress.config(maximum=1, value=1)
            self.status.set(f"Done: {self.video}")
            self.play_button.config(state="normal")
            self.folder_button.config(state="normal")
        elif self.stopping:
            self.status.set("Stopped. Press Create video to continue where it left off.")
        else:
            self.status.set("It did not finish. See the message below; pressing Create video continues where it stopped.")

    def close(self):
        self.stop()
        self.destroy()


def open_path(path: Path):
    if sys.platform == "win32":
        os.startfile(path)
    else:
        subprocess.Popen(["open" if sys.platform == "darwin" else "xdg-open", str(path)])


if __name__ == "__main__":
    App().mainloop()
