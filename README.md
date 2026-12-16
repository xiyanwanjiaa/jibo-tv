# 极播 TV 版

![License: GPLv3](https://img.shields.io/badge/License-GPLv3-blue.svg) ![Platform: Android TV](https://img.shields.io/badge/Platform-Android%20TV-green.svg) ![Version: 0.1.7-tv](https://img.shields.io/badge/Version-0.1.7--tv-orange.svg)

> 极播的电视版：横屏货架、遥控器走天下，片子在家里 NAS 上就直连过去播。

极播 TV 版是 [极播](https://github.com/xiyanwanjiaa/jibo-player) 的独立 TV 产品线，版本与更新记录自成一套。**无广告、无内购、无账号、不上传任何数据。** 本地文件与家里 NAS（SMB / WebDAV）直连，有视频源就能看。

![极播 TV 版主页](docs/img/jibo-tv-home.png)

![极播 TV 版媒体源](docs/img/jibo-tv-sources.png)

## 核心能力

1. **横屏遥控** — 全程横屏，侧边导航带文字标签，方向键遍历、确认键触发、返回逐层关；播放页菜单、选集、音轨、字幕、进度快进退全遥控可达。
2. **手机扫码填** — 遥控器打字太麻烦：添加 SMB / WebDAV 源、填 TMDB Key / ASSRT Token，都能手机扫码在手机上填好回传电视（本地填写入口保留）。
3. **三内核** — MPV 默认（画质），Exo、IJK 可切换；臻彩滤镜默认开、动漫档。电视盒子性能有限，TV 版不设超分。
4. **媒体库** — 扫描聚合、海报墙、剧集聚合，手动钉图与重新匹配都保留。
5. **小极原色主题** — 看板娘小极青绿原色一套，清晰原图不糊。

## 构建

见 [BUILDING.md](BUILDING.md)。预编译原生库（自编 FFmpeg、libmpv 等 .so）随仓库放在 `app/src/main/jniLibs/arm64-v8a/`，只发布 arm64-v8a。

## 许可

GPLv3，见 [LICENSE](LICENSE)；第三方组件见 [THIRD_PARTY.md](THIRD_PARTY.md)。

戏言玩家 与 Muse 好大儿 共同制作

## 极系列

- [极播](https://github.com/xiyanwanjiaa/jibo-player) — 手机本地播放器，NAS 直连
- [极清](https://github.com/xiyanwanjiaa/jiqing) — Windows 磁盘文件清理分析器
- 极调 — 天玑/骁龙 GPU 调度管理器（补 GPU 调度、按应用切档）
- [小极 · 极系列看板娘](https://xiyanwanjiaa.github.io/jiqing/xiaoji.html)
