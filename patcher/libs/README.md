# Vendored ASM dependencies

`SailsPatcher` uses [ASM](https://asm.ow2.io/) 9.10.1 (BSD-3-Clause) for
class-file reading, remapping, bytecode transformation, frame recomputation and
structural verification. The jars are vendored so the patcher build stays
offline-reproducible; `build.ps1` / `build.sh` shade them into the single
`patcher/SailsPatcher.jar` (users need only Java).

| Jar | SHA-1 |
| --- | --- |
| `asm-9.10.1.jar` | `ada2141c0cc52ee8f5c48cd5fa4ce0e794f22236` |
| `asm-tree-9.10.1.jar` | `e244332a17564c1d1572449399a842de35881be2` |
| `asm-analysis-9.10.1.jar` | `8d49f14d51f632cb1d87c88d1ceaf50db0d8af1b` |
| `asm-commons-9.10.1.jar` | `4229e4c55fd8e01c23f9fe9884075cc628aacc50` |
| `asm-util-9.10.1.jar` | `7bb9d450e8d4cbf9f9e04096c44bbfe7fba80b15` |

Source: `https://repo1.maven.org/maven2/org/ow2/asm/<artifact>/9.10.1/`.

The full BSD-3-Clause license text is in `ASM-LICENSE.txt` and is also embedded
under `META-INF/ASM-LICENSE.txt` inside the shaded `patcher/SailsPatcher.jar`.

<!-- G it H ub @ Star sailsClover -->