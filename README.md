# Koofr Hub for macOS

Native macOS desktop multi-cloud file explorer, Photo Hub, OpenStreetMap photo map, and Print Preprocessor built with **Kotlin & JetBrains Compose Multiplatform** (`com.example.koofrhub.macos`), matching the macOS Finder Blue palette (`#0A66FF` light / `#409CFF` dark).

## Build on GitHub Actions (Zero Local Xcode Required)
1. Create a new GitHub repository and push all files in this folder to `main`.
2. Open the **Actions** tab in your GitHub repository — the **Build macOS App (.dmg)** workflow runs automatically on `macos-latest`.
3. Download **`KoofrHub-macOS-Installer`** from the workflow run's **Artifacts** section, mount the `.dmg`, and drag **Koofr Hub** into `/Applications`.
   *(Tip: Pushing a version tag like `git tag v1.0.0 && git push --tags` also publishes a GitHub Release with the `.dmg` attached.)*

## Local macOS Run & Package
```bash
gradle run
gradle packageDmg
```
Output installer: `build/compose/binaries/main/dmg/Koofr Hub-1.0.0.dmg`

## Features
- **Multi-Cloud & Network Connections** (encrypted with AES-256-GCM in `~/Library/Application Support/KoofrHubMac/`):
  - **Koofr** (WebDAV `/dav/` + REST `/api/v2/mounts` discovery, linked Google Drive / OneDrive / Dropbox mounts, web deep links)
  - **Generic WebDAV** (Nextcloud, ownCloud, Synology, pCloud, Box, NAS)
  - **Google Drive** (REST API v3, local loopback PKCE OAuth `http://127.0.0.1:<port>/callback` with automatic refresh token renewal on HTTP 401, Google Docs/Sheets/Slides export)
  - **OneDrive** (Microsoft Graph v1.0, Device Code OAuth flow with auto-refresh, chunked upload > 4 MB)
  - **FTP / FTPS** (`commons-net`) & **SFTP** (`jsch`)
- **macOS Finder-Style File Manager**:
  - Persistent sidebar, breadcrumb bar, List & Grid views, right-click context menus, split-pane **Inspector**, global search (`This Folder` | `Mac Home` | `Cloud`)
  - **Recycle Bin** (restorable local delete), **Storage Analyzer & SHA-256 Duplicate Finder**, **ZIP Compress & Safe Extract**, **Batch Rename**, **MD5 / SHA-256 Checksums**, and **`/Applications` Manager**
- **Photo Hub & Interactive OpenStreetMap**:
  - Scans `~/Pictures`, `~/Downloads`, `~/Desktop`, and custom folders ordered by **Date Created** (EXIF `DateTimeOriginal` → Filename timestamp → File creation time)
  - 5 views: `Timeline`, `Albums`, `Map` (Street / Satellite / Topo layers with photo thumbnail clusters), `Favorites`, and `Cloud`
  - Fullscreen photo viewer with Left/Right keyboard arrows, zoom/pan, 90° rotate, slideshow, and EXIF/GPS inspector
- **Print Preprocessor Tool (`print_tool.html`)**:
  - Serves `print_tool.html` via an embedded loopback HTTP bridge so selected PDF, DOCX, XLSX, PPTX, and image files auto-load and export straight to `~/Downloads/Print-Queue/` and macOS Preview / system print.
