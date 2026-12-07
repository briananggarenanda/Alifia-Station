# Alifia Station (Web)

Aplikasi rental PS + kasir + stok + buku kas, berjalan sebagai PWA (HTML/JS) dan tersinkron lewat Google Apps Script + Google Sheets.

- `web/` — aplikasi (di-deploy ke GitHub Pages oleh `.github/workflows/deploy-web.yml`)
- `apps-script/Code.gs` — backend Apps Script (tempel di editor Apps Script, deploy sebagai Web app "Anyone")
- `web/test/` — tes otomatis (unit + end-to-end). Deploy otomatis dibatalkan kalau ada tes yang gagal.

Versi Android (APK) sudah dipensiunkan dan dihapus dari repo ini; riwayatnya tetap ada di git history.

Token (`ALIFIA_TOKEN`) hanya disimpan di Script Properties Apps Script dan di HP masing-masing. Jangan di-commit.
