//! Cicero — book reader narrator (desktop companion).
//! The Android app is the primary product; this Rust CLI prepares books
//! for narration: chapter splitting, narration plans, Pro unlock, and
//! speaking through the system speech engine when one is installed.
//! Std only, zero dependencies.

use std::env;
use std::fs;
use std::path::Path;
use std::process::{exit, Command};

const FREE_MINUTES_PER_DAY: u32 = 20;
const PRO_PRICE: u32 = 9;
const SUPPORT: &str = "amexsimoes@gmail.com";

// yyyymm -> SHA-256 of the normalised unlock code. Code list is private.
const CODE_HASHES: &[(&str, &str)] = &[
    ("202612", "60074c714400510ef2aec44d374d43abca504df8957e4c6813c9e6328316ae1e"),
    ("202701", "2b61d57cb8bad36f3b5df394fb67c6b644aa1759a00bc0259e4e3d88f940a49a"),
    ("202702", "e930f2effc43fbdcd2ac687474dd23d752b9cbfd097e4382cf7510744bde6b76"),
    ("202703", "85541a165868c00a5f92a36f7dc149d7351cb9b024e0db166fed4bf0fed02d96"),
    ("202704", "6fc6a125bd00e1db0e7eb80686a10ae6000fc9e10d055263c06d31b18c09dca4"),
    ("202705", "82afe7c4ad5a6294b08fff1e5faf64cff465af0a1d5fc07de3d629974a0564d8"),
    ("202706", "a9ef1da7d9bbbbe14ae90fa8b89c31955d57fbe371e37967590d63421b578f43"),
    ("202707", "3406559a3fe83bc4677e0585c8da89309e60bdb29fdeed48e2cad5b87e72b9ed"),
    ("202708", "f7e285f8d56c5b2fcd5b7e79c0ecfef2987a2d7ee74c0811d99f64a7a7e51f61"),
    ("202709", "54f2a28565431b40747736b8c9e1569071c545fc61d95ce76f63f546e5b96a2e"),
    ("202710", "a7e47c5cf6161dc6f057fb9ce7200277386f2b53d33168de83e38293ac83b224"),
    ("202711", "ef94226e74ab5043087ab32068105fe3a7cea5ac240f5da5b8d4e40cf174731a"),
    ("202712", "f0bf05a061c1d6e66df3352875a8c977a58850de88d46cbb5f8be3a6553abac7"),
    ("202801", "4d3f41515207acb20f54e8ce6219235ff6b4cd1032ef199f2de0f970277dfb69"),
    ("202802", "f801e6676128158ef9a3ab229acaef076b8d6869ff52d16648b20ccffd040282"),
    ("202803", "33866c44ef506c21a791ed91911ded989f0ae8af75a4ee48a103cb42a9b1eab1"),
    ("202804", "fd1a7c4ab241a1f4ebd4fb279e20c1967a1f77cca028fe4d71c3c5e83636aaf5"),
    ("202805", "706c98c125d0891a07c882347b18d4c5277a3c42779b5a3061c361bdd57671c2"),
    ("202806", "2579bb36f394ef193b55410c6d00bbe880a6498961a9eaca64f9cbb1f7601fc1"),
    ("202807", "3027dfc0e022255eea199a59be0913932ad7fe89b0ca9d985e10e37ff4814287"),
    ("202808", "9e87f434d24f7030d2937bc72582bee760111c26f0f70d688de3042a482863c2"),
    ("202809", "41de065ace49a8fb8a26d62f15aa36abc71b9ed5bbd596b123e5d1a2a5a6a187"),
    ("202810", "459d41f38b8a79a0e97b3b8e113875eea4899e3c1f35f96aadac3472eafbb97e"),
    ("202811", "ea57a9af58b97948fa12ad8aacb9eb8b5151ffcb90aa9a7d177f4c3d2de1b2d9"),
    ("202812", "765291e5af4ecad16eef2cd7220955a31d6559ad3706b0bd67bdd8caa4dcfd1a")
];

fn main() {
    let args: Vec<String> = env::args().collect();
    match args.get(1).map(|s| s.as_str()) {
        Some("plan") => {
            let path = need(&args, 2, "usage: cicero plan <book.txt>");
            let text = read(&path);
            let chapters = split_chapters(&text);
            let total: usize = chapters.iter().map(|(_, t)| t.len()).sum();
            println!("{} chapters, about {} minutes of narration.", chapters.len(), (total / 900).max(1));
            for (i, (title, body)) in chapters.iter().enumerate() {
                println!("{:>3}. {} (about {} min)", i + 1, title, (body.len() / 900).max(1));
            }
        }
        Some("narrate") => {
            let path = need(&args, 2, "usage: cicero narrate <book.txt> [chapter]");
            let chapter: usize = args.get(3).and_then(|s| s.parse().ok()).unwrap_or(1);
            let text = read(&path);
            let chapters = split_chapters(&text);
            let (_, body) = chapters.get(chapter - 1).unwrap_or_else(|| {
                eprintln!("No chapter {}. Book has {} chapters.", chapter, chapters.len());
                exit(2);
            });
            if !is_pro() {
                let mins = (body.len() / 900) as u32;
                if mins > FREE_MINUTES_PER_DAY {
                    eprintln!("This chapter is about {} minutes. Free Cicero narrates {} minutes a day.", mins, FREE_MINUTES_PER_DAY);
                    eprintln!("Cicero Pro is US${}/month for unlimited narration. Email {} to subscribe; your unlock code arrives by email.", PRO_PRICE, SUPPORT);
                    eprintln!("Unlock with: cicero unlock CCyyyymm-XXXX-XXXX-XXXX");
                    exit(3);
                }
            }
            narrate(body);
        }
        Some("export") => {
            if !is_pro() {
                eprintln!("Audio export is a Cicero Pro feature (US${}/month). Email {} to subscribe.", PRO_PRICE, SUPPORT);
                exit(3);
            }
            let path = need(&args, 2, "usage: cicero export <book.txt> <out-dir>");
            let out = need(&args, 3, "usage: cicero export <book.txt> <out-dir>");
            let text = read(&path);
            let chapters = split_chapters(&text);
            fs::create_dir_all(&out).expect("create output directory");
            for (i, (title, body)) in chapters.iter().enumerate() {
                let file = format!("{}/chapter-{:02}.txt", out, i + 1);
                fs::write(&file, format!("{}\n\n{}", title, body)).expect("write chapter");
                println!("Wrote {} (narration text; Android app exports audio)", file);
            }
        }
        Some("unlock") => {
            let code = need(&args, 2, "usage: cicero unlock CCyyyymm-XXXX-XXXX-XXXX");
            match unlock_until(&code, &today_yyyymm()) {
                Some(ym) => {
                    let dir = config_dir();
                    fs::create_dir_all(&dir).ok();
                    fs::write(Path::new(&dir).join("pro-until"), &ym).expect("save unlock");
                    println!("Cicero Pro unlocked until end of {}.", ym);
                }
                None => {
                    eprintln!("That code is not valid for this month.");
                    exit(3);
                }
            }
        }
        Some("status") => {
            if is_pro() {
                println!("Cicero Pro active.");
            } else {
                println!("Free Cicero: {} minutes of narration a day. Pro US${}/month: unlimited + export. Email {}.",
                    FREE_MINUTES_PER_DAY, PRO_PRICE, SUPPORT);
            }
        }
        _ => {
            println!("Cicero - the orator reads your books aloud.");
            println!("  cicero plan <book.txt>              chapters and narration minutes");
            println!("  cicero narrate <book.txt> [chapter] read aloud via system speech engine");
            println!("  cicero export <book.txt> <dir>      chapter files (Pro)");
            println!("  cicero unlock <code>                unlock Pro");
            println!("  cicero status");
            println!("Android app: EPUB/PDF/text import, voices, play/pause, audio export.");
        }
    }
}

fn need(args: &[String], i: usize, usage: &str) -> String {
    args.get(i).cloned().unwrap_or_else(|| { eprintln!("{}", usage); exit(2); })
}
fn read(path: &str) -> String {
    fs::read_to_string(path).unwrap_or_else(|e| { eprintln!("Cannot read {}: {}", path, e); exit(2); })
}
fn config_dir() -> String {
    if let Ok(x) = env::var("XDG_CONFIG_HOME") { return format!("{}/cicero", x); }
    let home = env::var("HOME").unwrap_or_else(|_| ".".into());
    format!("{}/.config/cicero", home)
}
fn today_yyyymm() -> String {
    // Days since epoch -> civil date (Howard Hinnant algorithm).
    let secs = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH).map(|d| d.as_secs()).unwrap_or(0);
    let z = (secs / 86400) as i64 + 719468;
    let era = if z >= 0 { z } else { z - 146096 } / 146097;
    let doe = z - era * 146097;
    let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
    let y = yoe + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let m = if mp < 10 { mp + 3 } else { mp - 9 };
    let y = if m <= 2 { y + 1 } else { y };
    format!("{:04}{:02}", y, m)
}
fn is_pro() -> bool {
    let file = Path::new(&config_dir()).join("pro-until");
    match fs::read_to_string(file) {
        Ok(s) => s.trim() >= today_yyyymm().as_str(),
        Err(_) => false,
    }
}
fn unlock_until(code: &str, today: &str) -> Option<String> {
    let norm: String = code.to_uppercase().chars().filter(|c| c.is_ascii_alphanumeric()).collect();
    if !norm.starts_with("CC") || norm.len() != 20 { return None; }
    let ym = &norm[2..8];
    if ym < today { return None; }
    let expected = CODE_HASHES.iter().find(|(k, _)| *k == ym).map(|(_, v)| *v)?;
    if sha256_hex(norm.as_bytes()) == expected { Some(ym.to_string()) } else { None }
}

pub fn split_chapters(raw: &str) -> Vec<(String, String)> {
    let text = raw.replace("\r\n", "\n");
    let mut starts: Vec<(usize, String)> = Vec::new();
    let mut offset = 0usize;
    for line in text.split('\n') {
        let t = line.trim();
        let lower = t.to_lowercase();
        let is_heading = ["chapter ", "part ", "book ", "bab "].iter().any(|p| {
            lower.starts_with(p) && t.len() <= 80
                && lower[p.len()..].chars().next().map(|c| c.is_ascii_digit() || "ivxlcdm".contains(c)).unwrap_or(false)
        });
        if is_heading { starts.push((offset, t.to_string())); }
        offset += line.len() + 1;
    }
    if starts.len() >= 2 {
        let mut out = Vec::new();
        if starts[0].0 > 200 {
            out.push(("Preface".to_string(), text[..starts[0].0].trim().to_string()));
        }
        for (i, (start, title)) in starts.iter().enumerate() {
            let end = starts.get(i + 1).map(|(s, _)| *s).unwrap_or(text.len());
            out.push((title.clone(), text[*start..end].trim().to_string()));
        }
        return out.into_iter().filter(|(_, b)| !b.trim().is_empty()).collect();
    }
    let mut out = Vec::new();
    let bytes = text.as_bytes();
    let mut i = 0usize;
    let mut n = 1;
    while i < text.len() {
        let mut end = (i + 6000).min(text.len());
        while end < text.len() && !text.is_char_boundary(end) { end += 1; }
        if end < text.len() {
            if let Some(cut) = text[i..end].rfind("\n\n") {
                if cut > 2000 { end = i + cut; }
            }
        }
        let _ = bytes;
        out.push((format!("Part {}", n), text[i..end].trim().to_string()));
        i = end;
        n += 1;
    }
    out.into_iter().filter(|(_, b)| !b.trim().is_empty()).collect()
}

fn narrate(body: &str) {
    // Speak through the system speech engine when present.
    for engine in ["espeak-ng", "espeak", "spd-say", "say"] {
        if Command::new(engine).arg("--version").output().is_ok()
            || engine == "say" && Command::new("say").arg("-v").arg("?").output().is_ok()
        {
            for chunk in chunks(body, 900) {
                let status = Command::new(engine).arg(&chunk).status();
                if status.is_err() { break; }
            }
            return;
        }
    }
    println!("No system speech engine found (install espeak-ng), or use the Cicero Android app.");
    println!("First passage:\n{}", chunks(body, 900).first().cloned().unwrap_or_default());
}

pub fn chunks(text: &str, max: usize) -> Vec<String> {
    let clean: String = text.split_whitespace().collect::<Vec<_>>().join(" ");
    let mut out = Vec::new();
    let mut cur = String::new();
    for sentence in clean.split(". ") {
        let s = sentence.trim();
        if s.is_empty() { continue; }
        if cur.len() + s.len() + 2 > max && !cur.is_empty() {
            out.push(cur.clone());
            cur.clear();
        }
        if !cur.is_empty() { cur.push_str(". "); }
        cur.push_str(s);
    }
    if !cur.is_empty() { out.push(cur); }
    out
}

// Minimal SHA-256 (FIPS 180-4), std only.
pub fn sha256_hex(data: &[u8]) -> String {
    const K: [u32; 64] = [
        0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,
        0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,
        0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,
        0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,
        0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,
        0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,0xd192e819,0xd6990624,0xf40e3585,0x106aa070,
        0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,
        0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2,
    ];
    let mut h: [u32; 8] = [0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19];
    let bit_len = (data.len() as u64) * 8;
    let mut msg = data.to_vec();
    msg.push(0x80);
    while (msg.len() % 64) != 56 { msg.push(0); }
    msg.extend_from_slice(&bit_len.to_be_bytes());
    for block in msg.chunks_exact(64) {
        let mut w = [0u32; 64];
        for i in 0..16 {
            w[i] = u32::from_be_bytes([block[i*4], block[i*4+1], block[i*4+2], block[i*4+3]]);
        }
        for i in 16..64 {
            let s0 = w[i-15].rotate_right(7) ^ w[i-15].rotate_right(18) ^ (w[i-15] >> 3);
            let s1 = w[i-2].rotate_right(17) ^ w[i-2].rotate_right(19) ^ (w[i-2] >> 10);
            w[i] = w[i-16].wrapping_add(s0).wrapping_add(w[i-7]).wrapping_add(s1);
        }
        let (mut a, mut b, mut c, mut d, mut e, mut f, mut g, mut hh) =
            (h[0], h[1], h[2], h[3], h[4], h[5], h[6], h[7]);
        for i in 0..64 {
            let s1 = e.rotate_right(6) ^ e.rotate_right(11) ^ e.rotate_right(25);
            let ch = (e & f) ^ ((!e) & g);
            let t1 = hh.wrapping_add(s1).wrapping_add(ch).wrapping_add(K[i]).wrapping_add(w[i]);
            let s0 = a.rotate_right(2) ^ a.rotate_right(13) ^ a.rotate_right(22);
            let maj = (a & b) ^ (a & c) ^ (b & c);
            let t2 = s0.wrapping_add(maj);
            hh = g; g = f; f = e; e = d.wrapping_add(t1);
            d = c; c = b; b = a; a = t1.wrapping_add(t2);
        }
        h = [h[0].wrapping_add(a), h[1].wrapping_add(b), h[2].wrapping_add(c), h[3].wrapping_add(d),
             h[4].wrapping_add(e), h[5].wrapping_add(f), h[6].wrapping_add(g), h[7].wrapping_add(hh)];
    }
    h.iter().map(|x| format!("{:08x}", x)).collect()
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn sha256_vectors() {
        assert_eq!(sha256_hex(b"abc"),
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assert_eq!(sha256_hex(b""),
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
    }
    #[test]
    fn chapters_split() {
        let text = format!("Chapter 1\n{}\nChapter 2\n{}",
            "Alpha speaks. ".repeat(40), "Beta answers. ".repeat(40));
        assert_eq!(split_chapters(&text).len(), 2);
    }
    #[test]
    fn chunks_bounded() {
        let cs = chunks(&"Sentence one is here. ".repeat(200), 300);
        assert!(!cs.is_empty());
        assert!(cs.iter().all(|c| c.len() <= 340));
    }
    #[test]
    fn bad_code_rejected() {
        assert!(unlock_until("CC202612-AAAA-AAAA-AAAA", "202612").is_none());
        assert!(unlock_until("nonsense", "202612").is_none());
    }
}
