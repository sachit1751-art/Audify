import { app, BrowserWindow, ipcMain, safeStorage, session } from "electron";
import fs from "node:fs";
import path from "node:path";
import { isTrustedSender } from "./ipc-guard.js";

const PARTITION = "persist:audify-spotify-login";
const LOGIN_URL =
  "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F";
const STORE_PATH = () =>
  path.join(app.getPath("userData"), "auth", "spotify-session.bin");
let loginWindow: BrowserWindow | null = null;

function readCookie(): string | null {
  try {
    const encrypted = fs.readFileSync(STORE_PATH());
    if (!safeStorage.isEncryptionAvailable()) return null;
    return safeStorage.decryptString(encrypted) || null;
  } catch {
    return null;
  }
}

function writeCookie(value: string | null): void {
  const file = STORE_PATH();
  fs.mkdirSync(path.dirname(file), { recursive: true });
  if (!value) {
    fs.rmSync(file, { force: true });
    return;
  }
  if (!safeStorage.isEncryptionAvailable())
    throw new Error("OS secure storage is unavailable.");
  fs.writeFileSync(file, safeStorage.encryptString(value), { mode: 0o600 });
}

async function captureCookie(): Promise<boolean> {
  const cookies = await session
    .fromPartition(PARTITION)
    .cookies.get({ url: "https://open.spotify.com" });
  const cookie = cookies.find((item) => item.name === "sp_dc" && item.value);
  if (!cookie) return false;
  writeCookie(cookie.value);
  for (const window of BrowserWindow.getAllWindows()) {
    if (!window.isDestroyed())
      window.webContents.send("spotify-auth:changed", true);
  }
  loginWindow?.close();
  loginWindow = null;
  return true;
}

export function registerSpotifyAuthIpc(): void {
  ipcMain.handle(
    "spotify-auth:status",
    (event) => isTrustedSender(event) && Boolean(readCookie()),
  );
  ipcMain.handle("spotify-auth:connect", (event) => {
    if (!isTrustedSender(event)) return false;
    if (loginWindow && !loginWindow.isDestroyed()) {
      loginWindow.focus();
      return true;
    }
    loginWindow = new BrowserWindow({
      width: 520,
      height: 760,
      minWidth: 420,
      minHeight: 560,
      title: "Connect Spotify — Audify",
      autoHideMenuBar: true,
      webPreferences: {
        partition: PARTITION,
        nodeIntegration: false,
        contextIsolation: true,
        sandbox: true,
      },
    });
    const view = loginWindow;
    const check = () => {
      void captureCookie().catch((error) =>
        console.error("[Spotify auth] cookie check failed", error),
      );
    };
    view.webContents.on("did-finish-load", check);
    view.webContents.on("did-navigate", check);
    view.webContents.setWindowOpenHandler(({ url }) => {
      try {
        const parsed = new URL(url);
        if (
          parsed.protocol === "https:" &&
          (parsed.hostname === "spotify.com" ||
            parsed.hostname.endsWith(".spotify.com") ||
            parsed.hostname.endsWith(".google.com") ||
            parsed.hostname.endsWith(".apple.com"))
        ) {
          void view.loadURL(url);
        }
      } catch {}
      return { action: "deny" };
    });
    view.on("closed", () => {
      if (loginWindow === view) loginWindow = null;
    });
    void view.loadURL(LOGIN_URL);
    return true;
  });
  ipcMain.handle("spotify-auth:disconnect", async (event) => {
    if (!isTrustedSender(event)) return false;
    writeCookie(null);
    const jar = session.fromPartition(PARTITION);
    const cookies = await jar.cookies.get({});
    for (const cookie of cookies) {
      if (cookie.domain?.includes("spotify.com")) {
        await jar.cookies
          .remove(
            `https://${cookie.domain.replace(/^\./, "")}${cookie.path}`,
            cookie.name,
          )
          .catch(() => undefined);
      }
    }
    for (const window of BrowserWindow.getAllWindows()) {
      if (!window.isDestroyed())
        window.webContents.send("spotify-auth:changed", false);
    }
    return true;
  });
}
