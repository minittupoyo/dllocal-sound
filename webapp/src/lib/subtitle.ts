export interface Cue { start: number; text: string }

const ts = (s: string) => {
  const m = s.trim().replace(",", ".").split(":").map(Number);
  return m.reduce((a, v) => a * 60 + v, 0);
};

export function parseSubtitle(text: string, path: string): Cue[] {
  const ext = path.split(".").pop()?.toLowerCase();
  const cues: Cue[] = [];
  if (ext === "lrc") {
    for (const line of text.split(/\r?\n/)) {
      const m = line.match(/^((?:\[\d+:\d+(?:[.:]\d+)?\])+)(.*)$/);
      if (!m) continue;
      for (const t of m[1].matchAll(/\[(\d+):(\d+(?:[.:]\d+)?)\]/g))
        cues.push({ start: Number(t[1]) * 60 + Number(t[2].replace(":", ".")), text: m[2].trim() });
    }
  } else if (ext === "vtt" || ext === "srt") {
    for (const block of text.replace(/\r/g, "").split(/\n\n+/)) {
      const lines = block.split("\n");
      const i = lines.findIndex((l) => l.includes("-->"));
      if (i < 0) continue;
      const start = ts(lines[i].split("-->")[0]);
      cues.push({ start, text: lines.slice(i + 1).join(" ").replace(/<[^>]+>/g, "").trim() });
    }
  } else {
    return [];
  }
  return cues.sort((a, b) => a.start - b.start);
}
