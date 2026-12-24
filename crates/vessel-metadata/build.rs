use std::env;
use std::fs;
use std::path::PathBuf;

fn main() {
    println!("cargo:rerun-if-env-changed=VESSEL_DEFAULT_TMDB_KEY");

    let key = env::var("VESSEL_DEFAULT_TMDB_KEY").unwrap_or_default();
    let trimmed = key.trim();

    let out_dir = PathBuf::from(env::var("OUT_DIR").expect("OUT_DIR"));
    let out_path = out_dir.join("default_tmdb_key.rs");

    if trimmed.is_empty() {
        fs::write(
            &out_path,
            "pub const OBF_TMDB_KEY: &[u8] = &[];\npub const OBF_TMDB_MASK: &[u8] = &[];\n",
        )
        .expect("write empty default_tmdb_key.rs");
        return;
    }

    // Simple deterministic XOR mask so the raw token never appears as a plaintext literal in binaries.
    let bytes = trimmed.as_bytes();
    let mut mask = Vec::with_capacity(32);
    let mut state: u32 = 0x9E37_79B9 ^ (bytes.len() as u32);
    for i in 0..32u32 {
        state = state.wrapping_mul(1664525).wrapping_add(1013904223 ^ i);
        let b = ((state >> 16) & 0xFF) as u8;
        mask.push(if b == 0 { 0x5A } else { b });
    }
    let obf: Vec<u8> = bytes
        .iter()
        .enumerate()
        .map(|(i, b)| b ^ mask[i % mask.len()])
        .collect();

    let fmt_bytes = |xs: &[u8]| -> String {
        xs.iter()
            .map(|b| format!("0x{b:02x}"))
            .collect::<Vec<_>>()
            .join(", ")
    };

    let code = format!(
        "pub const OBF_TMDB_KEY: &[u8] = &[{}];\npub const OBF_TMDB_MASK: &[u8] = &[{}];\n",
        fmt_bytes(&obf),
        fmt_bytes(&mask),
    );
    fs::write(&out_path, code).expect("write obfuscated default_tmdb_key.rs");
}
