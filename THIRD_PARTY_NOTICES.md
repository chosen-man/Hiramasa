# Third-party code in Hiramasa

Hiramasa itself is GPL-3.0-or-later (`LICENSE`). Its native library `libhayate.so` is one combined work of the code
below; because GPL code is part of it, the app as a whole is distributed under the GPL, version 3. The complete source
is public: this repository, [hamachi-engine](https://github.com/ushiushim0/hamachi-engine) (a fork of Henge, which holds the
other C libraries) and [metal2vulkan](https://github.com/ushiushim0/metal2vulkan), with the build scripts
([docs/BUILDING.md](docs/BUILDING.md)).

**Every part's copyright notice and full licence text** is in
[android/res/raw/licenses.txt](android/res/raw/licenses.txt), which the app shows under About > Third-party notices.
`tools/notices.py` writes that file from the sources; run it again when a library or a crate changes.

| Part | Licence | Where it comes from | In the app as |
| --- | --- | --- | --- |
| Hiramasa | GPL-3.0-or-later | https://github.com/ushiushim0/Hiramasa | the app, and `hayate-pvg` in `libhayate.so` |
| Henge, as hamachi-engine (changed) | GPL-2.0-or-later | https://github.com/Leviidev/Henge, https://github.com/ushiushim0/hamachi-engine | `libhayate.so` |
| metal2vulkan (changed) | GPL-2.0-or-later OR LGPL-3.0-or-later | https://github.com/steelbrain/metal2vulkan, https://github.com/ushiushim0/metal2vulkan | `libhayate.so` |
| idevicerestore | LGPL-3.0 | https://github.com/libimobiledevice/idevicerestore | `libhayate.so` |
| libimobiledevice | LGPL-2.1-or-later | https://github.com/libimobiledevice/libimobiledevice | `libhayate.so` |
| libimobiledevice-glue | LGPL-2.1-or-later | https://github.com/libimobiledevice/libimobiledevice-glue | `libhayate.so` |
| libirecovery | LGPL-2.1 | https://github.com/libimobiledevice/libirecovery | `libhayate.so` |
| libplist | LGPL-2.1-or-later | https://github.com/libimobiledevice/libplist | `libhayate.so` |
| libtatsu | LGPL-2.1-or-later | https://github.com/libimobiledevice/libtatsu | `libhayate.so` |
| libusbmuxd | LGPL-2.1-or-later | https://github.com/libimobiledevice/libusbmuxd | `libhayate.so` |
| usbmuxd | GPL-2.0 or GPL-3.0 | https://github.com/libimobiledevice/usbmuxd | `libhayate.so` |
| libusb (header only) | LGPL-2.1-or-later | https://github.com/libusb/libusb | `libhayate.so` |
| libzip | BSD-3-Clause | https://libzip.org | `libhayate.so` |
| Mbed TLS | Apache-2.0 OR GPL-2.0-or-later | https://github.com/Mbed-TLS/mbedtls | `libhayate.so` |
| libslirp | BSD-3-Clause and MIT | https://gitlab.freedesktop.org/slirp/libslirp | `libhayate.so` |
| LZFSE | BSD-3-Clause | https://github.com/lzfse/lzfse | `libhayate.so` |
| libadrenotools | BSD-2-Clause | https://github.com/bylaws/libadrenotools | `libhook_impl.so`, `libmain_hook.so`, `libfile_redirect_hook.so`, `libhayate_vk_shim.so` |
| linkernsbypass (changed) | BSD-2-Clause | https://github.com/bylaws/liblinkernsbypass | with libadrenotools |
| ash 0.38.0+1.3.281 (Rust) | MIT | https://github.com/ash-rs/ash | `libhayate.so` |
| block-buffer 0.12.1 (Rust) | MIT | https://github.com/RustCrypto/utils | `libhayate.so` |
| cfg-if 1.0.5 (Rust) | MIT | https://github.com/rust-lang/cfg-if | `libhayate.so` |
| cpufeatures 0.3.1 (Rust) | MIT | https://github.com/RustCrypto/utils | `libhayate.so` |
| crypto-common 0.2.2 (Rust) | MIT | https://github.com/RustCrypto/traits | `libhayate.so` |
| digest 0.11.3 (Rust) | MIT | https://github.com/RustCrypto/traits | `libhayate.so` |
| hybrid-array 0.4.15 (Rust) | MIT | https://github.com/RustCrypto/hybrid-array | `libhayate.so` |
| itoa 1.0.19 (Rust) | MIT | https://github.com/dtolnay/itoa | `libhayate.so` |
| libc 0.2.191 (Rust) | MIT | https://github.com/rust-lang/libc | `libhayate.so` |
| libloading 0.8.9 (Rust) | ISC | https://github.com/nagisa/rust_libloading/ | `libhayate.so` |
| memchr 2.8.3 (Rust) | MIT | https://github.com/BurntSushi/memchr | `libhayate.so` |
| serde_core 1.0.229 (Rust) | MIT | https://github.com/serde-rs/serde | `libhayate.so` |
| serde_json 1.0.154 (Rust) | MIT | https://github.com/serde-rs/json | `libhayate.so` |
| sha2 0.11.3 (Rust) | MIT | https://github.com/RustCrypto/hashes | `libhayate.so` |
| typenum 1.20.1 (Rust) | MIT | https://github.com/paholg/typenum | `libhayate.so` |
| zmij 1.0.23 (Rust) | MIT | https://github.com/dtolnay/zmij | `libhayate.so` |
| Rust's standard library | MIT OR Apache-2.0 | https://www.rust-lang.org | `libhayate.so` |
| LLVM libc++ and compiler-rt | Apache-2.0 WITH LLVM-exception | https://llvm.org | `libhayate.so` |

Notes

- idevicerestore's `COPYING` is the LGPL-3.0, while its source files say LGPL-2.1-or-later. Both allow the combined
  work to be under the GPL, version 3.
- Not part of the app: GPU drivers (Mesa Turnip), which the user downloads or imports, and any Apple software
  (firmware, AVPBooter, restore images, macOS). The user gets macOS from Apple's own servers.
