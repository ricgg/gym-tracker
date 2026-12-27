import { build } from "esbuild";
import { copyFile, mkdir } from "node:fs/promises";

const out = "../app/src/main/assets/chart";
await mkdir(out, { recursive: true });
await build({
  entryPoints: ["src/main.tsx"],
  outfile: `${out}/chart.js`,
  bundle: true,
  minify: true,
  format: "iife",
  target: "chrome90",
  charset: "utf8",
  legalComments: "eof",
  define: { "process.env.NODE_ENV": '"production"' },
  loader: { ".css": "css" },
});
await copyFile("src/index.html", `${out}/index.html`);
