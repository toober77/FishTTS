# Fish TTS

用 Fish Audio API 合成語音的 Android 小工具。輸入文字、選聲音、按送出，拿到 MP3 直接播放。

## 功能

- 新增自訂 Voice ID 並命名管理（無預設聲音）
- 64+ 語氣標籤按鈕面板（常用／情緒／進階／語調效果），點選插入文字
- 合成完成後可直接用「▶ 重播」再聽一次（修改文字或換聲音後會變回「合成」）
- 歷史紀錄：本機保存音檔與文字（最多 200 筆），可播放／暫停、複製文字、分享、刪除
- 合成完自動播放開關
- 檢查更新：開啟主畫面時安靜檢查（每天最多一次），有新版時設定頁最下方「應用程式更新」顯示小紅點；點擊後開啟更新視窗，可查看本版更新內容及 GitHub（或 Google Play）連結

## 下載

GitHub 版 APK：[Releases](https://github.com/toober77/FishTTS/releases)

## 使用

1. 到 fish.audio 註冊並建立 API key
2. App「設定」分頁貼上 key 並儲存（key 只存在手機 App 私人空間）
3. 到「聲音庫」分頁選聲音，回「合成」分頁輸入文字、按「合成」

合成走 `s3-pro-free` 免費模型，不扣 Fish 網頁點數。免費模型有公平使用限制，且可能下線；下線時 App 會回報錯誤，不會自動改用付費模型。

## 建置

需求：JDK 17、Android SDK 35。

本專案以 git submodule 引用共用更新 lib [AppUpdater](https://github.com/toober77/AppUpdater)，下載時請用：

```bash
git clone --recursive https://github.com/toober77/FishTTS.git
# 已經下載好的：git submodule update --init
```

```bash
./gradlew assembleDebug          # debug APK
./gradlew releaseGithub          # GitHub 版 release APK（用 release 金鑰簽章）
./gradlew releasePlay            # Play 版 release AAB
./gradlew testGithubDebugUnitTest testPlayDebugUnitTest   # 單元測試
```

- minSdk 29、targetSdk 35，UI 全部以程式碼建立，僅依賴 `androidx.core`。
- Release 簽章從外部 properties 檔讀取，預設 `/home/box/keystores/fishtts.properties`，可用環境變數 `FISHTTS_SIGNING_PROPERTIES` 覆寫。找不到檔案時 release 不簽章，但建置不會失敗。金鑰與密碼不放在 repo 裡。

## 注意

- 聲音庫裡的社群聲音授權狀態不一，使用自訂 ID 前請自行確認權利
- 送去合成的文字會經過 Fish Audio 伺服器，依其條款可能用於模型訓練
