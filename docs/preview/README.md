# Halcyon 交互预览

[Halcyon.html](./Halcyon.html) 是首页、音乐库、专辑、艺人、歌单和搜索的单页预览源码。可以直接用浏览器打开，也可以在仓库根目录运行以下命令。

```sh
node docs/preview/serve.cjs
```

打开 [本地预览](http://127.0.0.1:48679/Halcyon.html)。服务仅监听本机，兼容旧书签使用的 48678 端口。按 Ctrl+C 停止。

直接编辑 `Halcyon.html` 中的 HTML、CSS 和 JavaScript，保存后刷新浏览器即可。无需安装依赖或重新打包。曲目信息、歌词片段和封面为内嵌示例数据。播放、收藏、下载和目录扫描只在预览中模拟，不会修改手机或 Navidrome 的数据。
