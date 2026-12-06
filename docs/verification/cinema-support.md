# 影视模块与回归验证

验证日期：2026-12-05，合入日期：2026-12-06。基于远程 `853510a`，改动归入 `main`；DFMNext 同步至 `5c48a706bd6376d884da928ecc25608c34bfff9f`。

## 功能范围

- 主菜单新增追剧，追番与追剧使用不同图标。按后续要求暂时移除独立“影视”菜单入口；保留电影、电视剧、纪录片、综艺分类及排序实现。
- 影视搜索使用 `media_ft`，追剧使用 following `type=2`；明确保留 season ID，避免把失败的 season 请求回退为同数值的 media ID。
- 详情直接复用番剧详情、海报动态配色、评论、选集及缓存界面，展示全部分集分区和系列，支持追剧及返回列表刷新。
- 播放、连播、缓存 URL 刷新传递 `ep_id`、season ID 和真实 `season_type`；PGC 心跳使用对应的 `sub_type`。
- 简介用 `SelectionContainer` 替代复制按钮，保留点按展开和长按复制。
- 搜索使用 `numPages` 判断末页；成功响应的末页空 `result` 不再误报失败，真实失败保留原页重试。
- 播放器拖动提示保存最后有效的目标时间和手势差值，避免松手淡出时用 `dragProgress=-1` 计算出数千秒的错误数字。
- 影视搜索及追剧列表共用观看进度格式，例如“看到 全片 12:34”；覆盖数字集号、超过一小时、已看完及无记录。
- 番剧及影视详情、缓存选集按分集会员属性，在标题右侧展示现有大会员 logo；免费、限免、预告等不标注。

## UI

沿用现有 Wear Compose Material 3 `1.8.0-alpha03`，没有升级依赖。复用 `ScreenScaffold`、`TransformingLazyColumn`、`RecommendVideoCard`、番剧选集 Button/Dialog 和现有主题、圆屏变形及旋钮行为。

## 已执行检查

```shell
./gradlew :wear:compileLiteDebugKotlin :wear:compileFullDebugKotlin :wear:testLiteDebugUnitTest
./gradlew :wear:assembleLiteDebug :wear:assembleFullDebug -Porbit.universalApkOnly=true
git diff --check
```

全部通过；283 项单元测试，0 失败、0 错误。合入前检查日志保存在 `/tmp/orbit-main-integration-checks.log`。

## 账号与设备实测

使用已备份的大会员账号，在 Wear OS API 37 模拟器的隔离包 `com.qx.orbit.bili.cinematest` 测试，原应用未卸载、未清数据。

- 454×454、320dpi 圆屏（227dp）：四分类切换、排序、追剧列表、取消确认弹窗、影视详情、全部选集、评论页、缓存 4K 清晰度和音质选择。
- 《让子弹飞》真实播放，进度上报成功；追剧及取消追剧成功，最后恢复原始未追剧状态。
- `EVA` 搜索真实返回 7 条、1 页；滚动到底部未再出现失败按钮。直接请求第 2 页返回 `code=0` 且缺少 `result`，已纳入回归测试。
- 长按简介出现系统 Copy / Select all 菜单；复制按钮已移除。
- 正反向拖动录屏逐帧检查，松手淡出期间维持最后有效提示。
- 454×454、400dpi（约 182dp）配合 1.3 倍字体：检查分类页和分类弹窗；文字可见并可滚动。完成后恢复原密度和字体。
- 同一模拟器强制方屏布局模式检查分类、排序和内容切换；未使用独立物理方屏设备。
- 后续菜单调整已在 227dp 圆屏确认：独立影视入口隐藏、追番与追剧图标可区分。
- 分集真实 API 确认《让子弹飞》正片为会员内容，《幕末替身传说》第 1 集免费、第 2 集起为会员内容。会员 logo 的最终视觉检查及补回“看到”后的截图尚未完成。

截图及录屏位于 `/tmp/orbit-cinema-verification/`。未执行完整长视频文件下载到结束，也未覆盖实体手表的解码器差异。

有效 Cookie 备份位于 `/Users/yuchen/.codex/backups/orbit-cinema-20261205/cookie-export.json`，目录权限 700、文件权限 600；未将 Cookie 内容写入仓库或日志。临时剪贴板备份辅助应用已卸载，测试播放已停止。

## 参考

- 本地 BAC：`docs/bangumi/season_index.md`、`docs/bangumi/follow.md`、`docs/search/search_request.md`、`docs/video/report.md`。
- PiliPlus：`217fb54f51f6764176319bbdedab2a7522d75401`，核对分类搜索、following 类型、PGC 详情/播放和心跳分类。
