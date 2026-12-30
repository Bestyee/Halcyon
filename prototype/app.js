(() => {
  const I18N = {
    zh: {
      homeTitle: "听音乐",
      artists: "艺术家",
      albums: "专辑",
      recent: "最近播放",
      playlists: "歌单",
      downloads: "已下载",
      genres: "流派",
      years: "年份",
      recentlyAdded: "最近添加",
      library: "音乐库",
      search: "搜索",
      settings: "设置",
      lyricsSettings: "歌词",
      playAll: "播放全部",
      downloadAlbum: "下载专辑",
      allDownloaded: "已全部下载",
      downloadPlaylist: "下载歌单",
      downloading: (done, total) => `正在下载 ${done}/${total}`,
      songsCount: (n) => `${n} 首歌曲`,
      albumsCount: (n) => `${n} 张`,
      artistsCount: (n) => `${n} 位`,
      playlistsCount: (n) => `${n} 个`,
      genresCount: (n) => `${n} 种`,
      yearsCount: (n) => `${n} 个`,
      deleteLocalTitle: "删除本地下载",
      deleteLocalOne: (title) => `仅删除「${title}」的本地离线文件，不会影响 Navidrome 服务器上的曲库。`,
      deleteLocalBatch: (n) => `仅删除已选 ${n} 首歌曲的本地离线文件，不会影响 Navidrome 服务器上的曲库。`,
      clearAllTitle: "清空本地下载",
      clearAllMsg: (n) => `仅删除本机全部 ${n} 首离线音频文件，不会影响 Navidrome 服务器上的曲库。`,
      cancel: "取消",
      confirmDelete: "删除本地下载",
      emptyDownloadsTitle: "还没有已下载的歌曲",
      emptyDownloadsSub: "在专辑、歌单或歌曲列表中点击下载，即可离线播放",
      toastDownloaded: (n) => `已下载 ${n} 首歌曲`,
      toastDeleted: (n) => `已删除 ${n} 首本地下载`,
      toastAlreadyDone: "所选歌曲均已下载",
      toastCancelled: "已取消下载",
      searchPlaceholder: "搜索歌曲、艺术家、专辑…",
      intro: "介绍",
      newPlaylist: "新建歌单",
      multiSelect: "多选",
      done: "完成",
      navHome: "首页",
      navLibrary: "音乐库",
      navPlaylists: "歌单",
      navSearch: "搜索",
    },
    en: {
      homeTitle: "Listen",
      artists: "Artists",
      albums: "Albums",
      recent: "Recently Played",
      playlists: "Playlists",
      downloads: "Downloads",
      genres: "Genres",
      years: "Years",
      recentlyAdded: "Recently Added",
      library: "Library",
      search: "Search",
      settings: "Settings",
      lyricsSettings: "Lyrics",
      playAll: "Play All",
      downloadAlbum: "Download Album",
      allDownloaded: "Downloaded",
      downloadPlaylist: "Download Playlist",
      downloading: (done, total) => `Downloading ${done}/${total}`,
      songsCount: (n) => `${n} ${n === 1 ? "song" : "songs"}`,
      albumsCount: (n) => `${n} albums`,
      artistsCount: (n) => `${n} artists`,
      playlistsCount: (n) => `${n} playlist`,
      genresCount: (n) => `${n} genres`,
      yearsCount: (n) => `${n} years`,
      deleteLocalTitle: "Remove Local Download",
      deleteLocalOne: (title) => `Remove only the local offline file for "${title}". Your Navidrome server library will not be affected.`,
      deleteLocalBatch: (n) => `Remove local offline files for ${n} selected songs. Your Navidrome server library will not be affected.`,
      clearAllTitle: "Clear Local Downloads",
      clearAllMsg: (n) => `Remove all ${n} local offline audio files on this device. Your Navidrome server library will not be affected.`,
      cancel: "Cancel",
      confirmDelete: "Remove Local",
      emptyDownloadsTitle: "No downloaded songs yet",
      emptyDownloadsSub: "Tap Download in an album, playlist, or song list to listen offline",
      toastDownloaded: (n) => `Downloaded ${n} ${n === 1 ? "song" : "songs"}`,
      toastDeleted: (n) => `Removed ${n} local ${n === 1 ? "download" : "downloads"}`,
      toastAlreadyDone: "All selected songs are already downloaded",
      toastCancelled: "Download cancelled",
      searchPlaceholder: "Search songs, artists, albums…",
      intro: "About",
      newPlaylist: "New Playlist",
      multiSelect: "Select",
      done: "Done",
      navHome: "Home",
      navLibrary: "Library",
      navPlaylists: "Playlists",
      navSearch: "Search",
    },
  };

  const SONGS = [
    {
      id: "life-will-change",
      title: "Life Will Change",
      artist: "目黒将司 • Lyn",
      albumId: "p5-ost",
      album: "Persona 5 Original Soundtrack",
      year: "2017",
      genre: "游戏原声",
      durationSec: 262,
      durationLabel: "04:22",
      sizeMb: 46.4,
      hr: true,
      cover: "assets/p5_ost.jpg",
      lyrics: [
        { p: "It's not a game", t: "这不是一场游戏" },
        { p: "I'm not a robot AI challenging you", t: "我不是在向你发起战斗的AI机器人" },
        { p: "I'm not a phantom", t: "我真实存在" },
        { p: "I'm in your face and", t: "离你近在咫尺" },
        { p: "I'm here to see it through", t: "已经对你了若指掌" },
        { p: "Right before your eyes", t: "就在你的眼前" },
        { p: "Watch us multiply", t: "我们的队伍逐渐壮大" },
        { p: "Come to claim our rights.It's time!", t: "来取回我们的权利 是时候了！" },
        { p: "As our power grows", t: "我们的力量渐渐增强" },
        { p: "Tryin' to stop us shows", t: "若试图停止我们的表演" },
        { p: "Might as well go try'n stop time", t: "还不如试着去停止时间" },
        { p: "So you know that we're out there", t: "你知道我们就在那里" },
        { p: "Swatting lies in the making", t: "将正在编织的谎言击碎" },
      ],
    },
    {
      id: "chiling",
      title: "赤伶",
      artist: "HITA",
      albumId: "chiling",
      album: "赤伶",
      year: "2018",
      genre: "国风",
      durationSec: 266,
      durationLabel: "04:26",
      sizeMb: 77.0,
      hr: true,
      cover: "assets/chiling.jpg",
      lyrics: [
        { p: "戏一折 水袖起落", t: "" },
        { p: "唱悲欢唱离合 无关我", t: "" },
        { p: "扇开合 锣鼓响又默", t: "" },
        { p: "戏中情戏外人 凭谁说", t: "" },
        { p: "位卑未敢忘忧国", t: "" },
        { p: "哪怕无人知我", t: "" },
      ],
    },
    {
      id: "hatsumode",
      title: "初詣",
      artist: "目黒将司",
      albumId: "p5r-ost",
      album: "Persona 5 Royal Original Soundtrack",
      year: "2020",
      genre: "游戏原声",
      durationSec: 174,
      durationLabel: "02:54",
      sizeMb: 28.2,
      hr: false,
      cover: "assets/p5r.jpg",
      lyrics: [
        { p: "纯音乐 · 请欣赏", t: "" },
      ],
    },
    {
      id: "gentle-madman",
      title: "Gentle Madman",
      artist: "目黒将司",
      albumId: "p5r-ost",
      album: "Persona 5 Royal Original Soundtrack",
      year: "2020",
      genre: "游戏原声",
      durationSec: 192,
      durationLabel: "03:12",
      sizeMb: 34.5,
      hr: true,
      cover: "assets/p5r.jpg",
      lyrics: [
        { p: "纯音乐 · 请欣赏", t: "" },
      ],
    },
    {
      id: "keep-your-faith",
      title: "Keep Your Faith",
      artist: "目黒将司",
      albumId: "p5r-ost",
      album: "Persona 5 Royal Original Soundtrack",
      year: "2020",
      genre: "游戏原声",
      durationSec: 215,
      durationLabel: "03:35",
      sizeMb: 41.8,
      hr: true,
      cover: "assets/p5r.jpg",
      lyrics: [
        { p: "纯音乐 · 请欣赏", t: "" },
      ],
    },
    {
      id: "throw-away-your-mask",
      title: "Throw Away Your Mask",
      artist: "目黒将司 • Lyn",
      albumId: "p5r-ost",
      album: "Persona 5 Royal Original Soundtrack",
      year: "2020",
      genre: "游戏原声",
      durationSec: 238,
      durationLabel: "03:58",
      sizeMb: 49.1,
      hr: true,
      cover: "assets/p5r.jpg",
      lyrics: [
        { p: "Don't sleep through dreams that can come true", t: "别在能够成真的梦中沉睡" },
        { p: "No more tears shall drop from your cheeks anymore", t: "你的脸颊不再需要滑落泪水" },
        { p: "You won't need to strive for greatness", t: "你不必再苦苦追逐伟大" },
        { p: "Believe in me that you don't need to suffer from anything", t: "相信我，你无需承受任何痛苦" },
      ],
    },
  ];

  const ALBUMS = [
    {
      id: "chiling",
      title: "赤伶",
      artist: "HITA",
      year: "2018",
      genre: "国风",
      cover: "assets/chiling.jpg",
      songIds: ["chiling"],
    },
    {
      id: "p5-ost",
      title: "Persona 5 Original Soundtrack",
      artist: "目黒将司 • Lyn",
      year: "2017",
      genre: "游戏原声",
      cover: "assets/p5_ost.jpg",
      songIds: ["life-will-change"],
    },
    {
      id: "p5r-ost",
      title: "Persona 5 Royal Original Soundtrack",
      artist: "目黒将司 • Lyn",
      year: "2020",
      genre: "游戏原声",
      cover: "assets/p5r.jpg",
      songIds: ["hatsumode", "gentle-madman", "keep-your-faith", "throw-away-your-mask"],
    },
    {
      id: "guofeng-pick",
      title: "红昭愿 · 国风精选",
      artist: "流芒菌 • HITA",
      year: "2018",
      genre: "国风",
      cover: "assets/guofeng.jpg",
      songIds: ["chiling"],
    },
  ];

  const PLAYLISTS = [
    {
      id: "late-night",
      title: "深夜常听 · Navidrome",
      desc: "精选常听的高解析度曲目，适合离线缓存到手机",
      cover: "assets/p5_ost.jpg",
      songIds: ["life-will-change", "chiling", "throw-away-your-mask"],
    },
  ];

  const state = {
    route: "home",
    history: [],
    selectedAlbumId: "chiling",
    selectedPlaylistId: "late-night",
    theme: "light",
    lang: "zh",
    currentSongId: "life-will-change",
    isPlaying: false,
    progress: 0.23,
    lyricIndex: 8, // "As our power grows" / "我们的力量渐渐增强"
    showBilingual: true,
    showPlayerControls: true,
    downloadedIds: new Set(),
    downloadJob: null, // { targetKey, total, done, timerId }
    multiSelect: false,
    selectedForDelete: new Set(),
    searchQuery: "",
    hideCreditInfo: true,
    pauseHighlightCurrent: true,
  };

  // DOM refs
  const phoneShell = document.getElementById("phoneShell");
  const ambientBackdrop = document.getElementById("ambientBackdrop");
  const statusBar = document.getElementById("statusBar");
  const screenHost = document.getElementById("screenHost");
  const miniPlayer = document.getElementById("miniPlayer");
  const bottomDock = document.getElementById("bottomDock");
  const toastPill = document.getElementById("toastPill");
  const modalScrim = document.getElementById("modalScrim");
  const confirmSheet = document.getElementById("confirmSheet");
  const routeGrid = document.getElementById("routeGrid");

  const t = () => I18N[state.lang];
  const songById = (id) => SONGS.find((s) => s.id === id) || SONGS[0];
  const albumById = (id) => ALBUMS.find((a) => a.id === id) || ALBUMS[0];
  const playlistById = (id) => PLAYLISTS.find((p) => p.id === id) || PLAYLISTS[0];

  // SVG icon helpers
  const ICONS = {
    back: `<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M15 18l-6-6 6-6"/></svg>`,
    shuffle: `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M16 3h5v5"/><path d="M4 20L21 3"/><path d="M21 16v5h-5"/><path d="M15 15l6 6"/><path d="M4 4l5 5"/></svg>`,
    chart: `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 17 9 11 13 15 21 7"/></svg>`,
    settings: `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linejoin="round"><polygon points="12 2 20.5 7 20.5 17 12 22 3.5 17 3.5 7"/><circle cx="12" cy="12" r="3.2"/></svg>`,
    artist: `<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="1.9"><circle cx="12" cy="8.5" r="3.5"/><path d="M5.5 19.5a6.5 6.5 0 0 1 13 0" stroke-linecap="round"/></svg>`,
    album: `<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="1.9"><rect x="4" y="4" width="16" height="16" rx="3.5"/><circle cx="12" cy="12" r="3"/></svg>`,
    playOutline: `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><polygon points="7 4.5 19.5 12 7 19.5"/></svg>`,
    playFill: `<svg viewBox="0 0 24 24" width="20" height="20" fill="currentColor"><path d="M7.5 4.8a1.2 1.2 0 0 1 1.82-1.03l11.2 6.7a1.2 1.2 0 0 1 0 2.06l-11.2 6.7A1.2 1.2 0 0 1 7.5 18.2V4.8z"/></svg>`,
    pauseFill: `<svg viewBox="0 0 24 24" width="20" height="20" fill="currentColor"><rect x="6" y="4.5" width="4.2" height="15" rx="1.4"/><rect x="13.8" y="4.5" width="4.2" height="15" rx="1.4"/></svg>`,
    prev: `<svg viewBox="0 0 24 24" width="20" height="20" fill="currentColor"><rect x="4.5" y="5.5" width="2.4" height="13" rx="1"/><path d="M18.5 6.2a1 1 0 0 0-1.52-.85l-8.8 5.8a1 1 0 0 0 0 1.7l8.8 5.8a1 1 0 0 0 1.52-.85V6.2z"/></svg>`,
    next: `<svg viewBox="0 0 24 24" width="20" height="20" fill="currentColor"><rect x="17.1" y="5.5" width="2.4" height="13" rx="1"/><path d="M5.5 6.2a1 1 0 0 1 1.52-.85l8.8 5.8a1 1 0 0 1 0 1.7l-8.8 5.8a1 1 0 0 1-1.52-.85V6.2z"/></svg>`,
    playlist: `<svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><line x1="4" y1="7" x2="15" y2="7"/><line x1="4" y1="12" x2="15" y2="12"/><line x1="4" y1="17" x2="11" y2="17"/><polygon points="16 14 21 17 16 20" fill="currentColor" stroke="none"/></svg>`,
    download: `<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 4v11"/><path d="M7.5 11.5L12 16l4.5-4.5"/><path d="M4 17.5v1a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-1"/></svg>`,
    check: `<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><polyline points="4.5 12.5 9.5 17.5 19.5 7.5"/></svg>`,
    trash: `<svg viewBox="0 0 24 24" width="19" height="19" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M8 6V4a1 1 0 0 1 1-1h6a1 1 0 0 1 1 1v2"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><line x1="10" y1="11" x2="10" y2="17"/><line x1="14" y1="11" x2="14" y2="17"/></svg>`,
    multiselect: `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 7 5 9 8 5"/><line x1="11" y1="7" x2="21" y2="7"/><polyline points="3 13 5 15 8 11"/><line x1="11" y1="13" x2="21" y2="13"/><line x1="11" y1="19" x2="21" y2="19"/></svg>`,
    search: `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="11" cy="11" r="7"/><line x1="20" y1="20" x2="16.2" y2="16.2"/></svg>`,
    sort: `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><line x1="4" y1="6" x2="14" y2="6"/><line x1="4" y1="12" x2="11" y2="12"/><line x1="4" y1="18" x2="8" y2="18"/><path d="M17 6v12m0 0l-3-3m3 3l3-3"/></svg>`,
    home: `<svg viewBox="0 0 24 24" width="21" height="21" fill="currentColor"><path d="M12 3.4l8.4 7.1a1 1 0 0 1-.65 1.76H18.5V19a1.5 1.5 0 0 1-1.5 1.5h-3.5v-5h-3v5H7A1.5 1.5 0 0 1 5.5 19v-6.74H4.25a1 1 0 0 1-.65-1.76L12 3.4z"/></svg>`,
    music: `<svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/></svg>`,
    list: `<svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><rect x="4" y="4" width="16" height="16" rx="3"/><line x1="8" y1="9" x2="16" y2="9"/><line x1="8" y1="13" x2="16" y2="13"/><line x1="8" y1="17" x2="13" y2="17"/></svg>`,
    repeat: `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="17 2 21 6 17 10"/><path d="M3 11V9a4 4 0 0 1 4-4h14"/><polyline points="7 22 3 18 7 14"/><path d="M21 13v2a4 4 0 0 1-4 4H3"/></svg>`,
    queue: `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><line x1="4" y1="6" x2="20" y2="6"/><line x1="4" y1="12" x2="14" y2="12"/><line x1="4" y1="18" x2="14" y2="18"/><polygon points="17 12 21 15 17 18" fill="currentColor" stroke="none"/></svg>`,
    chevron: `<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="9 6 15 12 9 18"/></svg>`,
    more: `<svg viewBox="0 0 24 24" width="18" height="18" fill="currentColor"><circle cx="12" cy="5.5" r="1.5"/><circle cx="12" cy="12" r="1.5"/><circle cx="12" cy="18.5" r="1.5"/></svg>`,
    heart: `<svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20.8 5.6a5.2 5.2 0 0 0-7.4 0L12 7l-1.4-1.4a5.2 5.2 0 0 0-7.4 7.4l1.4 1.4L12 21l7.4-6.6 1.4-1.4a5.2 5.2 0 0 0 0-7.4z"/></svg>`,
  };

  let toastTimer = null;
  function showToast(msg) {
    toastPill.textContent = msg;
    toastPill.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastPill.classList.remove("show"), 2200);
  }

  function openConfirm({ title, message, confirmText, onConfirm }) {
    confirmSheet.innerHTML = `
      <div class="confirm-title">${title}</div>
      <div class="confirm-msg">${message}</div>
      <div class="confirm-actions">
        <button type="button" class="confirm-btn cancel" id="modalCancel">${t().cancel}</button>
        <button type="button" class="confirm-btn danger" id="modalConfirm">${confirmText}</button>
      </div>
    `;
    modalScrim.classList.add("open");
    modalScrim.setAttribute("aria-hidden", "false");
    document.getElementById("modalCancel").onclick = closeConfirm;
    document.getElementById("modalConfirm").onclick = () => {
      closeConfirm();
      onConfirm();
    };
  }

  function closeConfirm() {
    modalScrim.classList.remove("open");
    modalScrim.setAttribute("aria-hidden", "true");
  }
  modalScrim.addEventListener("click", (e) => {
    if (e.target === modalScrim) closeConfirm();
  });

  function navigate(route, opts = {}) {
    if (route !== state.route && !opts.replace) {
      state.history.push(state.route);
    }
    if (opts.albumId) state.selectedAlbumId = opts.albumId;
    if (opts.playlistId) state.selectedPlaylistId = opts.playlistId;
    state.multiSelect = false;
    state.selectedForDelete.clear();
    state.route = route;
    screenHost.scrollTop = 0;
    render();
  }

  function goBack() {
    const prev = state.history.pop() || "home";
    state.multiSelect = false;
    state.selectedForDelete.clear();
    state.route = prev;
    render();
  }

  function playSong(songId, openPlayer = false) {
    const changed = state.currentSongId !== songId;
    state.currentSongId = songId;
    state.isPlaying = true;
    if (changed) {
      state.progress = 0.08;
      state.lyricIndex = 0;
    }
    if (openPlayer) navigate("player");
    else render();
  }

  function togglePlay() {
    state.isPlaying = !state.isPlaying;
    render();
  }

  function switchTrack(delta) {
    const idx = SONGS.findIndex((s) => s.id === state.currentSongId);
    const next = SONGS[(idx + delta + SONGS.length) % SONGS.length];
    state.currentSongId = next.id;
    state.progress = 0.12;
    state.lyricIndex = Math.min(2, next.lyrics.length - 1);
    render();
  }

  function startBatchDownload(songIds, targetKey) {
    if (state.downloadJob) {
      cancelDownload();
      return;
    }
    const missing = songIds.filter((id) => !state.downloadedIds.has(id));
    if (missing.length === 0) {
      showToast(t().toastAlreadyDone);
      return;
    }
    state.downloadJob = { targetKey, total: missing.length, done: 0, timerId: null };
    render();

    const step = () => {
      if (!state.downloadJob) return;
      const nextId = missing[state.downloadJob.done];
      state.downloadedIds.add(nextId);
      state.downloadJob.done += 1;
      if (state.downloadJob.done >= state.downloadJob.total) {
        const count = state.downloadJob.done;
        state.downloadJob = null;
        showToast(t().toastDownloaded(count));
        render();
      } else {
        render();
        state.downloadJob.timerId = setTimeout(step, 700);
      }
    };
    state.downloadJob.timerId = setTimeout(step, 650);
  }

  function cancelDownload() {
    if (!state.downloadJob) return;
    clearTimeout(state.downloadJob.timerId);
    state.downloadJob = null;
    showToast(t().toastCancelled);
    render();
  }

  function totalDownloadedMb() {
    let sum = 0;
    state.downloadedIds.forEach((id) => {
      const s = SONGS.find((x) => x.id === id);
      if (s) sum += s.sizeMb;
    });
    return sum;
  }

  function formatMb(mb) {
    return mb >= 100 ? `${Math.round(mb)} MB` : `${mb.toFixed(1).replace(/\.0$/, "")} MB`;
  }

  // Live playback lyric ticker
  setInterval(() => {
    if (!state.isPlaying) return;
    const song = songById(state.currentSongId);
    state.progress += 0.008;
    if (state.progress >= 1) state.progress = 0;
    const nextIdx = Math.min(song.lyrics.length - 1, Math.floor(state.progress * song.lyrics.length));
    if (nextIdx !== state.lyricIndex) {
      state.lyricIndex = nextIdx;
      if (state.route === "player" || state.route === "lyrics") {
        renderScreenOnly();
      }
    } else if (state.route === "player") {
      const fill = document.querySelector(".glow-fill");
      if (fill) fill.style.width = `${Math.round(state.progress * 100)}%`;
    }
    const ring = document.getElementById("miniRingProgress");
    if (ring) {
      const c = 2 * Math.PI * 21;
      ring.style.strokeDashoffset = `${c * (1 - state.progress)}`;
    }
  }, 500);

  // =========================
  // Screen Renderers
  // =========================
  function renderHome() {
    const L = t();
    const dlCount = state.downloadedIds.size;
    return `
      <div class="page-scroll">
        <div class="top-bar">
          <h1 class="top-title">${L.homeTitle}</h1>
          <div class="top-actions">
            <button class="icon-btn" data-action="shuffle-all" title="随机播放">${ICONS.shuffle}</button>
            <button class="icon-btn" data-action="toast-stats" title="音乐回忆">${ICONS.chart}</button>
            <button class="icon-btn" data-nav="settings" title="${L.settings}">${ICONS.settings}</button>
          </div>
        </div>

        <div class="shortcut-row">
          <button class="shortcut-item" data-nav="library">
            <span class="shortcut-bubble" style="--ring-color:#FFC928">${ICONS.artist}</span>
            <span class="shortcut-name">${L.artists}</span>
            <span class="shortcut-sub">${L.artistsCount(16)}</span>
          </button>
          <button class="shortcut-item" data-nav="albums">
            <span class="shortcut-bubble" style="--ring-color:#438CFF">${ICONS.album}</span>
            <span class="shortcut-name">${L.albums}</span>
            <span class="shortcut-sub">${L.albumsCount(12)}</span>
          </button>
          <button class="shortcut-item" data-nav="library">
            <span class="shortcut-bubble" style="--ring-color:#FF9633">${ICONS.playOutline}</span>
            <span class="shortcut-name">${L.recent}</span>
            <span class="shortcut-sub">${L.songsCount(1)}</span>
          </button>
          <button class="shortcut-item" data-nav="playlists">
            <span class="shortcut-bubble" style="--ring-color:#F05C65">${ICONS.playlist}</span>
            <span class="shortcut-name">${L.playlists}</span>
            <span class="shortcut-sub">${L.playlistsCount(PLAYLISTS.length)}</span>
          </button>
        </div>

        <div class="tile-grid">
          <button class="glass-tile" data-nav="downloads">
            <span class="glass-tile-title">${L.downloads}</span>
            <span class="glass-tile-sub">${L.songsCount(dlCount)}</span>
          </button>
          <button class="glass-tile" data-nav="albums">
            <span class="glass-tile-title">${L.genres}</span>
            <span class="glass-tile-sub">${L.genresCount(7)}</span>
          </button>
          <button class="glass-tile" data-nav="albums">
            <span class="glass-tile-title">${L.years}</span>
            <span class="glass-tile-sub">${L.yearsCount(9)}</span>
          </button>
        </div>

        <h2 class="section-heading">${L.recentlyAdded}</h2>
        <div class="song-list">
          ${SONGS.map((s) => renderSongRow(s)).join("")}
        </div>
      </div>
    `;
  }

  function renderSongRow(s) {
    const isCurrent = s.id === state.currentSongId;
    const isDl = state.downloadedIds.has(s.id);
    return `
      <div class="song-row" data-play="${s.id}">
        <img class="song-cover" src="${s.cover}" alt="${s.title}" />
        <div class="song-meta">
          <div class="song-title ${isCurrent ? "playing" : ""}">${s.title}</div>
          <div class="song-sub">
            ${s.hr ? `<span class="hr-badge">HR</span>` : ""}
            ${isDl ? `<span class="dl-dot" title="已下载">${ICONS.check}</span>` : ""}
            <span>${s.artist}</span>
          </div>
        </div>
        <button class="icon-btn" data-open-album="${s.albumId}" title="查看专辑">${ICONS.more}</button>
      </div>
    `;
  }

  function renderLibrary() {
    const L = t();
    return `
      <div class="page-scroll">
        <div class="top-bar">
          <h1 class="top-title">${L.library}</h1>
          <div class="top-actions">
            <button class="icon-btn" data-nav="downloads" title="${L.downloads}">${ICONS.download}</button>
            <button class="icon-btn" data-nav="search" title="${L.search}">${ICONS.search}</button>
          </div>
        </div>
        <div class="pill-bar-row">
          <span style="font-size:13px;opacity:0.65">${L.songsCount(SONGS.length)} · Navidrome</span>
          <button class="pill-chip accent" data-action="dl-all-library">${ICONS.download} <span>${L.downloads}</span></button>
        </div>
        <div class="song-list">
          ${SONGS.map((s) => renderSongRow(s)).join("")}
        </div>
      </div>
    `;
  }

  function renderAlbums() {
    const L = t();
    return `
      <div class="page-scroll">
        <div class="top-bar">
          <div class="top-bar-left">
            <button class="icon-btn" data-back>${ICONS.back}</button>
            <h1 class="top-title">${L.albums} (${ALBUMS.length})</h1>
          </div>
          <div class="top-actions">
            <button class="icon-btn" data-nav="search">${ICONS.search}</button>
          </div>
        </div>
        <div class="albums-grid">
          ${ALBUMS.map((a) => `
            <div class="album-card" data-open-album="${a.id}">
              <img class="album-card-cover" src="${a.cover}" alt="${a.title}" />
              <div class="album-card-title">${a.title}</div>
              <div class="album-card-sub">${a.songIds.length} 首 · ${a.year} · ${a.artist}</div>
            </div>
          `).join("")}
        </div>
      </div>
    `;
  }

  function renderAlbumDetail() {
    const L = t();
    const album = albumById(state.selectedAlbumId);
    const tracks = album.songIds.map(songById);
    const allDl = tracks.every((s) => state.downloadedIds.has(s.id));
    const isBusy = state.downloadJob && state.downloadJob.targetKey === `album:${album.id}`;
    const totalSec = tracks.reduce((acc, s) => acc + s.durationSec, 0);
    const mm = String(Math.floor(totalSec / 60)).padStart(2, "0");
    const ss = String(totalSec % 60).padStart(2, "0");

    let dlBtnClass = "";
    let dlIcon = ICONS.download;
    let dlLabel = L.downloadAlbum;
    if (isBusy) {
      dlBtnClass = "active";
      dlLabel = L.downloading(state.downloadJob.done, state.downloadJob.total);
    } else if (allDl) {
      dlBtnClass = "done";
      dlIcon = ICONS.check;
      dlLabel = L.allDownloaded;
    }

    return `
      <div class="page-scroll no-dock">
        <div class="top-bar">
          <button class="icon-btn" data-back>${ICONS.back}</button>
          <div class="top-actions">
            <button class="icon-btn" data-nav="downloads" title="${L.downloads}">${ICONS.multiselect}</button>
            <button class="icon-btn" data-nav="search">${ICONS.search}</button>
            <button class="icon-btn">${ICONS.sort}</button>
          </div>
        </div>

        <div class="album-hero">
          <img class="album-hero-cover" src="${album.cover}" alt="${album.title}" />
          <div class="album-hero-info">
            <h1 class="album-hero-title">${album.title}</h1>
            <div class="album-hero-meta">${album.artist}<br/>${album.year}</div>
            <div class="album-intro-link">${L.intro} ›</div>
          </div>
        </div>

        <div class="album-action-pill">
          <button class="album-play-btn" data-play="${tracks[0].id}">
            ${ICONS.playOutline}
            <span>${L.playAll}</span>
          </button>
          <span class="album-pill-divider"></span>
          <button class="album-dl-btn ${dlBtnClass}" data-dl-album="${album.id}">
            ${dlIcon}
            <span>${dlLabel}</span>
          </button>
        </div>

        <div class="album-sub-bar">
          ${ICONS.shuffle}
          <span>${L.songsCount(tracks.length)} · ${mm}:${ss} · 曲目顺序 · 升序</span>
        </div>

        <div class="disc-header">DISC 1 (${tracks.length} / ${mm}:${ss})</div>
        <div>
          ${tracks.map((s, idx) => `
            <div class="album-track-row" data-play="${s.id}">
              <span class="track-num">${idx + 1}</span>
              <div class="song-meta">
                <div class="song-title ${s.id === state.currentSongId ? "playing" : ""}">${s.title}</div>
                <div class="song-sub">
                  ${s.hr ? `<span class="hr-badge">HR</span>` : ""}
                  <span>${s.artist}</span>
                </div>
              </div>
              <span class="track-dur">${s.durationLabel}</span>
              <span style="opacity:0.45">${ICONS.more}</span>
            </div>
          `).join("")}
        </div>

        <div class="related-group">
          <div class="related-label">${L.years}</div>
          <div class="related-row">
            <img class="related-thumb" src="assets/joker.jpg" alt="${album.year}" />
            <div>
              <div class="song-title">${album.year}</div>
              <div class="song-sub">2 首歌曲 · 09:09 · 2 张专辑</div>
            </div>
          </div>
        </div>

        <div class="related-group">
          <div class="related-label">${L.genres}</div>
          <div class="related-row">
            <img class="related-thumb" src="assets/guofeng.jpg" alt="${album.genre}" />
            <div>
              <div class="song-title">${album.genre}</div>
              <div class="song-sub">3 首歌曲 · 10:17 · 3 张专辑</div>
            </div>
          </div>
        </div>

        <div class="related-group">
          <div class="related-label">${L.artists}</div>
          <div class="related-row">
            <img class="related-thumb circle" src="${album.cover}" alt="${album.artist}" />
            <div>
              <div class="song-title">${album.artist}</div>
              <div class="song-sub">${L.songsCount(tracks.length)} · ${mm}:${ss} · 1 张专辑</div>
            </div>
          </div>
        </div>
      </div>
    `;
  }

  function renderPlaylists() {
    const L = t();
    return `
      <div class="page-scroll">
        <div class="top-bar">
          <h1 class="top-title">${L.playlists}</h1>
          <div class="top-actions">
            <button class="icon-btn" data-nav="search">${ICONS.search}</button>
            <button class="icon-btn">${ICONS.sort}</button>
          </div>
        </div>
        <div class="pill-bar-row">
          <span style="font-size:13px;opacity:0.65">${L.playlistsCount(PLAYLISTS.length)} · 最近更新</span>
          <button class="pill-chip" data-action="toast-new-pl">+ ${L.newPlaylist}</button>
        </div>
        <div class="song-list">
          ${PLAYLISTS.map((pl) => `
            <div class="glass-tile" style="height:auto;flex-direction:row;align-items:center;gap:14px" data-open-playlist="${pl.id}">
              <img class="song-cover" style="width:56px;height:56px;border-radius:14px" src="${pl.cover}" alt="${pl.title}" />
              <div class="song-meta">
                <div class="glass-tile-title">${pl.title}</div>
                <div class="glass-tile-sub" style="margin-top:4px">${L.songsCount(pl.songIds.length)} · ${pl.desc}</div>
              </div>
              <span style="opacity:0.45">${ICONS.chevron}</span>
            </div>
          `).join("")}
        </div>
      </div>
    `;
  }

  function renderPlaylistDetail() {
    const L = t();
    const pl = playlistById(state.selectedPlaylistId);
    const tracks = pl.songIds.map(songById);
    const allDl = tracks.every((s) => state.downloadedIds.has(s.id));
    const isBusy = state.downloadJob && state.downloadJob.targetKey === `pl:${pl.id}`;

    return `
      <div class="page-scroll no-dock">
        <div class="top-bar">
          <div class="top-bar-left">
            <button class="icon-btn" data-back>${ICONS.back}</button>
            <h1 class="top-title">${pl.title}</h1>
          </div>
          <div class="top-actions">
            <button class="icon-btn" data-nav="downloads">${ICONS.download}</button>
          </div>
        </div>
        <div class="pill-bar-row">
          <div style="display:flex;align-items:center;gap:10px">
            <button class="dl-play-circle" data-play="${tracks[0].id}">${ICONS.playFill}</button>
            <span class="dl-summary-text">${L.songsCount(tracks.length)}</span>
          </div>
          <button class="pill-chip ${allDl || isBusy ? "accent" : ""}" data-dl-playlist="${pl.id}">
            ${allDl && !isBusy ? ICONS.check : ICONS.download}
            <span>${isBusy ? L.downloading(state.downloadJob.done, state.downloadJob.total) : (allDl ? L.allDownloaded : L.downloadPlaylist)}</span>
          </button>
        </div>
        <div class="song-list">
          ${tracks.map((s) => renderSongRow(s)).join("")}
        </div>
      </div>
    `;
  }

  function renderDownloads() {
    const L = t();
    const dlSongs = Array.from(state.downloadedIds).reverse().map(songById);
    const totalMb = totalDownloadedMb();
    const hasDl = dlSongs.length > 0;

    return `
      <div class="page-scroll no-dock">
        <div class="top-bar">
          <div class="top-bar-left">
            <button class="icon-btn" data-back>${ICONS.back}</button>
            <h1 class="top-title">${state.multiSelect ? `${state.selectedForDelete.size} 已选` : L.downloads}</h1>
          </div>
          <div class="top-actions">
            ${hasDl && !state.multiSelect ? `
              <button class="icon-btn" data-action="toggle-multiselect" title="${L.multiSelect}">${ICONS.multiselect}</button>
              <button class="icon-btn" data-action="clear-all-dl" title="${L.clearAllTitle}">${ICONS.trash}</button>
            ` : ""}
            ${state.multiSelect ? `
              <button class="pill-chip" data-action="toggle-multiselect">${L.done}</button>
              ${state.selectedForDelete.size > 0 ? `<button class="icon-btn" style="color:var(--danger)" data-action="delete-selected-dl">${ICONS.trash}</button>` : ""}
            ` : ""}
          </div>
        </div>

        ${state.downloadJob ? `
          <div class="dl-progress-banner">
            <span>${L.downloading(state.downloadJob.done, state.downloadJob.total)}…</span>
            <button type="button" class="dl-cancel-btn" data-action="cancel-dl">${L.cancel}</button>
          </div>
        ` : ""}

        ${hasDl ? `
          <div class="dl-summary-bar">
            <button class="dl-play-circle" data-play="${dlSongs[0].id}" title="${L.playAll}">${ICONS.playFill}</button>
            <button class="icon-btn" data-action="shuffle-dl">${ICONS.shuffle}</button>
            <span class="dl-summary-text">${L.songsCount(dlSongs.length)} · ${formatMb(totalMb)}</span>
          </div>

          <div class="song-list">
            ${dlSongs.map((s) => {
              const checked = state.selectedForDelete.has(s.id);
              return `
                <div class="song-row" ${state.multiSelect ? `data-select-dl="${s.id}"` : `data-play="${s.id}"`}>
                  ${state.multiSelect ? `<span class="check-circle ${checked ? "checked" : ""}">${checked ? ICONS.check : ""}</span>` : ""}
                  <img class="song-cover" src="${s.cover}" alt="${s.title}" />
                  <div class="song-meta">
                    <div class="song-title ${s.id === state.currentSongId ? "playing" : ""}">${s.title}</div>
                    <div class="song-sub">${s.artist} · ${s.album} · ${formatMb(s.sizeMb)}</div>
                  </div>
                  ${!state.multiSelect ? `<button class="icon-btn" data-del-one="${s.id}" title="${L.deleteLocalTitle}">${ICONS.trash}</button>` : ""}
                </div>
              `;
            }).join("")}
          </div>
        ` : `
          <div class="dl-empty">
            <div class="dl-empty-icon">${ICONS.download.replace('width="18"', 'width="44"').replace('height="18"', 'height="44"')}</div>
            <div class="dl-empty-title">${L.emptyDownloadsTitle}</div>
            <div class="dl-empty-sub">${L.emptyDownloadsSub}</div>
          </div>
        `}
      </div>
    `;
  }

  function renderSearch() {
    const L = t();
    const q = state.searchQuery.trim().toLowerCase();
    const filtered = q
      ? SONGS.filter((s) =>
          s.title.toLowerCase().includes(q) ||
          s.artist.toLowerCase().includes(q) ||
          s.album.toLowerCase().includes(q)
        )
      : SONGS;
    return `
      <div class="page-scroll">
        <div class="top-bar">
          <h1 class="top-title">${L.search}</h1>
        </div>
        <div class="search-input-wrap">
          ${ICONS.search}
          <input type="text" id="searchInput" value="${state.searchQuery}" placeholder="${L.searchPlaceholder}" />
        </div>
        <div class="song-list">
          ${filtered.map((s) => renderSongRow(s)).join("")}
        </div>
      </div>
    `;
  }

  function renderSettings() {
    const L = t();
    const dlMb = totalDownloadedMb();
    return `
      <div class="page-scroll no-dock">
        <div class="top-bar" style="position:relative">
          <button class="icon-btn" data-back>${ICONS.back}</button>
          <span class="top-title-center">${L.settings}</span>
          <span style="width:36px"></span>
        </div>

        <div class="settings-group-label">个性化</div>
        <div class="settings-card">
          <div class="settings-item" data-action="toggle-theme">
            <div>
              <div class="settings-item-title">外观与主页</div>
              <div class="settings-item-sub">主题、语言、液态玻璃、自定义图片和首页布局</div>
            </div>
            <span style="opacity:0.45">${ICONS.chevron}</span>
          </div>
          <div class="settings-item" data-nav="lyricsSettings">
            <div>
              <div class="settings-item-title">歌词</div>
              <div class="settings-item-sub">歌词样式、实时活动通知与蓝牙歌词</div>
            </div>
            <span style="opacity:0.45">${ICONS.chevron}</span>
          </div>
        </div>

        <div class="settings-group-label">音乐与播放</div>
        <div class="settings-card">
          <div class="settings-item">
            <div>
              <div class="settings-item-title">Navidrome 源配置</div>
              <div class="settings-item-sub">管理 Navidrome 服务器地址并切换正在使用的服务器</div>
            </div>
            <span style="opacity:0.45">${ICONS.chevron}</span>
          </div>
          <div class="settings-item">
            <div>
              <div class="settings-item-title">音频</div>
              <div class="settings-item-sub">播放、解码、随机和音频焦点</div>
            </div>
            <span style="opacity:0.45">${ICONS.chevron}</span>
          </div>
          <div class="settings-item">
            <div>
              <div class="settings-item-title">音乐库与扫描</div>
              <div class="settings-item-sub">冷启动同步、艺术家分隔符与专辑合并</div>
            </div>
            <span style="opacity:0.45">${ICONS.chevron}</span>
          </div>
        </div>

        <div class="settings-group-label">维护</div>
        <div class="settings-card">
          <div class="settings-item" data-nav="downloads">
            <div>
              <div class="settings-item-title">清除本地已下载音频</div>
              <div class="settings-item-sub">仅删除已下载到本机的离线音频文件（当前 ${formatMb(dlMb)}），不影响 Navidrome 服务器</div>
            </div>
            <span style="opacity:0.45">${ICONS.chevron}</span>
          </div>
        </div>
      </div>
    `;
  }

  function renderLyricsSettings() {
    return `
      <div class="page-scroll no-dock">
        <div class="top-bar">
          <div class="top-bar-left">
            <button class="icon-btn" data-back>${ICONS.back}</button>
            <h1 class="top-title">歌词</h1>
          </div>
        </div>
        <div class="settings-card">
          <div class="settings-item">
            <div>
              <div class="settings-item-title">播放页歌词对齐</div>
              <div class="settings-item-sub">选择歌词水平对齐方式</div>
            </div>
            <span style="font-size:13px;opacity:0.65">左对齐</span>
          </div>
          <div class="settings-item">
            <div>
              <div class="settings-item-title">暂停时仅高亮当前歌词</div>
              <div class="settings-item-sub">关闭后，暂停播放时会高亮显示全部歌词</div>
            </div>
            <input type="checkbox" class="ios-switch" id="swPauseHL" ${state.pauseHighlightCurrent ? "checked" : ""} />
          </div>
          <div class="settings-item">
            <div>
              <div class="settings-item-title">隐藏歌词额外信息</div>
              <div class="settings-item-sub">隐藏“作词：”“作曲：”“编曲：”等歌词署名信息</div>
            </div>
            <input type="checkbox" class="ios-switch" id="swHideCredit" ${state.hideCreditInfo ? "checked" : ""} />
          </div>
          <div class="settings-item">
            <div>
              <div class="settings-item-title">暮光黑胶双语合并高亮</div>
              <div class="settings-item-sub">原文与翻译合在一起作为当前句高亮显示</div>
            </div>
            <input type="checkbox" class="ios-switch" id="swBilingualInApp" ${state.showBilingual ? "checked" : ""} />
          </div>
        </div>
      </div>
    `;
  }

  function renderTwilightPlayer() {
    const song = songById(state.currentSongId);
    const idx = Math.max(0, Math.min(state.lyricIndex, song.lyrics.length - 1));
    const prevLine = song.lyrics[idx - 1];
    const currLine = song.lyrics[idx];
    const nextLine = song.lyrics[idx + 1];

    return `
      <div class="twilight-page" id="twilightPage">
        <button class="twilight-dismiss-pill" data-back title="返回">${ICONS.back}</button>

        <div class="twilight-vinyl-stage">
          <div class="vinyl-disc-wrap" data-action="toggle-play" title="点击播放/暂停">
            <div class="vinyl-disc ${state.isPlaying ? "spinning" : ""}">
              <img class="vinyl-center-art" src="${song.cover}" alt="${song.title}" />
              <span class="vinyl-spindle"></span>
            </div>
          </div>

          <svg class="tonearm ${state.isPlaying ? "engaged" : ""}" viewBox="0 0 60 220" aria-hidden="true">
            <defs>
              <linearGradient id="armMetal" x1="0" y1="0" x2="1" y2="0">
                <stop offset="0%" stop-color="#e4e7ee"/>
                <stop offset="50%" stop-color="#9a9ea8"/>
                <stop offset="100%" stop-color="#d7dae2"/>
              </linearGradient>
            </defs>
            <circle cx="30" cy="30" r="14" fill="#2b2c34" stroke="url(#armMetal)" stroke-width="3"/>
            <circle cx="30" cy="30" r="6" fill="#17171c"/>
            <path d="M30 44 L30 162 L24 182" fill="none" stroke="url(#armMetal)" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/>
            <rect x="17" y="176" width="14" height="24" rx="3" fill="#2c2d36" stroke="#c8ccd6" stroke-width="1.5"/>
          </svg>
        </div>

        <div class="twilight-meta">
          <div class="twilight-title">${song.title}</div>
          <div class="twilight-artist">${song.artist}</div>
        </div>

        <div class="twilight-controls-slot">
          ${state.showPlayerControls ? `
            <div class="twilight-transport">
              <button class="tw-btn" data-action="toast-mode">${ICONS.repeat}</button>
              <button class="tw-btn" data-action="prev-track">${ICONS.prev}</button>
              <button class="tw-btn play-circle" data-action="toggle-play">${state.isPlaying ? ICONS.pauseFill : ICONS.playFill}</button>
              <button class="tw-btn" data-action="next-track">${ICONS.next}</button>
              <button class="tw-btn" data-nav="lyrics" title="全屏歌词">${ICONS.queue}</button>
            </div>
          ` : `
            <div class="twilight-bars" data-action="toggle-controls" title="展开控制栏">
              ${Array.from({ length: 12 }, (_, i) => `<span style="animation-delay:${(i * 0.09).toFixed(2)}s;animation-play-state:${state.isPlaying ? "running" : "paused"}"></span>`).join("")}
            </div>
          `}
        </div>

        <div class="twilight-lyrics-slot" data-nav="lyrics" title="点击进入全屏歌词">
          <div class="tw-lyric-prev">${prevLine ? prevLine.p : ""}</div>
          <div class="tw-lyric-current">
            <div class="tw-lyric-primary">${currLine ? currLine.p : ""}</div>
            ${state.showBilingual && currLine && currLine.t ? `<div class="tw-lyric-trans">${currLine.t}</div>` : ""}
          </div>
          <div class="tw-lyric-next">${nextLine ? nextLine.p : ""}</div>
        </div>

        <div class="glow-seek" id="glowSeek">
          <div class="glow-track">
            <div class="glow-fill" style="width:${Math.round(state.progress * 100)}%"></div>
          </div>
        </div>
      </div>
    `;
  }

  function renderFullLyrics() {
    const song = songById(state.currentSongId);
    return `
      <div class="lyrics-full-page">
        <div class="lyrics-header">
          <img class="lyrics-header-cover" src="${song.cover}" alt="${song.title}" data-back title="返回暮光黑胶" />
          <div class="song-meta">
            <div class="song-title" style="font-size:17px">${song.title}</div>
            <div class="song-sub" style="opacity:0.76">${song.artist}</div>
          </div>
          <button class="icon-btn" style="color:#fff" data-action="toggle-play">${state.isPlaying ? ICONS.pauseFill : ICONS.playFill}</button>
          <button class="icon-btn" style="color:#fff" data-back>${ICONS.heart}</button>
        </div>

        <div class="lyrics-scroll">
          ${song.lyrics.map((line, i) => `
            <div class="lyric-block ${i === state.lyricIndex ? "active" : ""}" data-seek-lyric="${i}">
              <div class="lyric-block-main">${line.p}</div>
              ${state.showBilingual && line.t ? `<div class="lyric-block-sub">${line.t}</div>` : ""}
            </div>
          `).join("")}
        </div>
      </div>
    `;
  }

  function renderMiniPlayer() {
    const song = songById(state.currentSongId);
    const hideMini = state.route === "player" || state.route === "lyrics";
    const showDock = ["home", "library", "playlists", "search", "albums"].includes(state.route);

    miniPlayer.classList.toggle("hidden", hideMini);
    miniPlayer.classList.toggle("no-dock", !showDock);

    const r = 21;
    const c = 2 * Math.PI * r;
    const offset = c * (1 - state.progress);

    miniPlayer.innerHTML = `
      <div class="mini-cover-wrap">
        <svg class="mini-ring" viewBox="0 0 46 46" width="46" height="46">
          <circle cx="23" cy="23" r="${r}" fill="none" stroke="rgba(128,128,140,0.18)" stroke-width="2.2"/>
          <circle id="miniRingProgress" cx="23" cy="23" r="${r}" fill="none" stroke="#3B7BFF" stroke-width="2.2"
            stroke-dasharray="${c}" stroke-dashoffset="${offset}" stroke-linecap="round"/>
        </svg>
        <img class="mini-cover ${state.isPlaying ? "spinning" : ""}" src="${song.cover}" alt="${song.title}" />
      </div>
      <div class="mini-info">
        <div class="mini-title">${song.title}</div>
        <div class="mini-artist">${song.artist}</div>
      </div>
      <div class="mini-controls">
        <button class="mini-ctrl-btn" data-action="prev-track">${ICONS.prev}</button>
        <button class="mini-ctrl-btn primary" data-action="toggle-play">${state.isPlaying ? ICONS.pauseFill : ICONS.playFill}</button>
        <button class="mini-ctrl-btn" data-action="next-track">${ICONS.next}</button>
      </div>
    `;
  }

  function renderBottomDock() {
    const L = t();
    const showDock = ["home", "library", "playlists", "search", "albums"].includes(state.route);
    bottomDock.classList.toggle("hidden", !showDock);
    const tabs = [
      { id: "home", label: L.navHome, icon: ICONS.home },
      { id: "library", label: L.navLibrary, icon: ICONS.music },
      { id: "playlists", label: L.navPlaylists, icon: ICONS.list },
      { id: "search", label: L.navSearch, icon: ICONS.search },
    ];
    const activeTab = state.route === "albums" ? "home" : state.route;
    bottomDock.innerHTML = tabs.map((tab) => `
      <button type="button" class="dock-item ${activeTab === tab.id ? "active" : ""}" data-tab="${tab.id}">
        ${tab.icon}
        <span class="dock-label">${tab.label}</span>
      </button>
    `).join("");
  }

  function renderInspectorRoutes() {
    const routes = [
      { id: "home", label: "首页 Home" },
      { id: "player", label: "暮光黑胶 Player" },
      { id: "lyrics", label: "全屏双语歌词" },
      { id: "albumDetail", label: "专辑详情 (下载)" },
      { id: "downloads", label: `已下载 (${state.downloadedIds.size})` },
      { id: "playlistDetail", label: "歌单详情 (下载)" },
      { id: "settings", label: "设置 Settings" },
      { id: "lyricsSettings", label: "歌词设置" },
    ];
    routeGrid.innerHTML = routes.map((r) => `
      <button type="button" class="route-btn ${state.route === r.id ? "active" : ""}" data-jump="${r.id}">${r.label}</button>
    `).join("");
  }

  function renderScreenOnly() {
    const map = {
      home: renderHome,
      library: renderLibrary,
      albums: renderAlbums,
      albumDetail: renderAlbumDetail,
      playlists: renderPlaylists,
      playlistDetail: renderPlaylistDetail,
      downloads: renderDownloads,
      search: renderSearch,
      settings: renderSettings,
      lyricsSettings: renderLyricsSettings,
      player: renderTwilightPlayer,
      lyrics: renderFullLyrics,
    };
    screenHost.innerHTML = (map[state.route] || renderHome)();
    bindScreenEvents();
  }

  function render() {
    phoneShell.setAttribute("data-theme", state.theme);
    const isImmersive = state.route === "player" || state.route === "lyrics";
    const isSolid = state.route === "albumDetail" || state.route === "downloads" || state.route === "playlistDetail";

    ambientBackdrop.classList.toggle("hidden", isImmersive);
    ambientBackdrop.classList.toggle("solid-surface", isSolid);
    statusBar.classList.toggle("light-ink", isImmersive);

    renderScreenOnly();
    renderMiniPlayer();
    renderBottomDock();
    renderInspectorRoutes();

    // Sync inspector toggles
    document.getElementById("toggleBilingual").checked = state.showBilingual;
    document.getElementById("toggleControls").checked = state.showPlayerControls;
  }

  function bindScreenEvents() {
    screenHost.querySelectorAll("[data-nav]").forEach((el) => {
      el.addEventListener("click", (e) => {
        e.stopPropagation();
        navigate(el.dataset.nav);
      });
    });

    screenHost.querySelectorAll("[data-back]").forEach((el) => {
      el.addEventListener("click", (e) => {
        e.stopPropagation();
        goBack();
      });
    });

    screenHost.querySelectorAll("[data-play]").forEach((el) => {
      el.addEventListener("click", (e) => {
        if (e.target.closest("[data-open-album]") || e.target.closest("[data-del-one]")) return;
        playSong(el.dataset.play, false);
      });
    });

    screenHost.querySelectorAll("[data-open-album]").forEach((el) => {
      el.addEventListener("click", (e) => {
        e.stopPropagation();
        navigate("albumDetail", { albumId: el.dataset.openAlbum });
      });
    });

    screenHost.querySelectorAll("[data-open-playlist]").forEach((el) => {
      el.addEventListener("click", (e) => {
        e.stopPropagation();
        navigate("playlistDetail", { playlistId: el.dataset.openPlaylist });
      });
    });

    screenHost.querySelectorAll("[data-dl-album]").forEach((el) => {
      el.addEventListener("click", () => {
        const album = albumById(el.dataset.dlAlbum);
        startBatchDownload(album.songIds, `album:${album.id}`);
      });
    });

    screenHost.querySelectorAll("[data-dl-playlist]").forEach((el) => {
      el.addEventListener("click", () => {
        const pl = playlistById(el.dataset.dlPlaylist);
        startBatchDownload(pl.songIds, `pl:${pl.id}`);
      });
    });

    screenHost.querySelectorAll("[data-del-one]").forEach((el) => {
      el.addEventListener("click", (e) => {
        e.stopPropagation();
        const s = songById(el.dataset.delOne);
        openConfirm({
          title: t().deleteLocalTitle,
          message: t().deleteLocalOne(s.title),
          confirmText: t().confirmDelete,
          onConfirm: () => {
            state.downloadedIds.delete(s.id);
            showToast(t().toastDeleted(1));
            render();
          },
        });
      });
    });

    screenHost.querySelectorAll("[data-select-dl]").forEach((el) => {
      el.addEventListener("click", () => {
        const id = el.dataset.selectDl;
        if (state.selectedForDelete.has(id)) state.selectedForDelete.delete(id);
        else state.selectedForDelete.add(id);
        render();
      });
    });

    screenHost.querySelectorAll("[data-seek-lyric]").forEach((el) => {
      el.addEventListener("click", () => {
        const song = songById(state.currentSongId);
        state.lyricIndex = Number(el.dataset.seekLyric);
        state.progress = (state.lyricIndex + 0.3) / Math.max(1, song.lyrics.length);
        render();
      });
    });

    screenHost.querySelectorAll("[data-action]").forEach((el) => {
      el.addEventListener("click", (e) => {
        e.stopPropagation();
        const act = el.dataset.action;
        if (act === "toggle-play") togglePlay();
        else if (act === "prev-track") switchTrack(-1);
        else if (act === "next-track") switchTrack(1);
        else if (act === "toggle-controls") {
          state.showPlayerControls = !state.showPlayerControls;
          render();
        } else if (act === "toggle-theme") {
          state.theme = state.theme === "light" ? "dark" : "light";
          syncInspectorSegs();
          render();
        } else if (act === "shuffle-all") {
          const rand = SONGS[Math.floor(Math.random() * SONGS.length)];
          playSong(rand.id, false);
          showToast(`正在随机播放：${rand.title}`);
        } else if (act === "shuffle-dl") {
          const list = Array.from(state.downloadedIds);
          if (list.length) playSong(list[Math.floor(Math.random() * list.length)], false);
        } else if (act === "toggle-multiselect") {
          state.multiSelect = !state.multiSelect;
          state.selectedForDelete.clear();
          render();
        } else if (act === "cancel-dl") {
          cancelDownload();
        } else if (act === "clear-all-dl") {
          const n = state.downloadedIds.size;
          openConfirm({
            title: t().clearAllTitle,
            message: t().clearAllMsg(n),
            confirmText: t().confirmDelete,
            onConfirm: () => {
              state.downloadedIds.clear();
              showToast(t().toastDeleted(n));
              render();
            },
          });
        } else if (act === "delete-selected-dl") {
          const ids = Array.from(state.selectedForDelete);
          openConfirm({
            title: t().deleteLocalTitle,
            message: t().deleteLocalBatch(ids.length),
            confirmText: t().confirmDelete,
            onConfirm: () => {
              ids.forEach((id) => state.downloadedIds.delete(id));
              state.selectedForDelete.clear();
              state.multiSelect = false;
              showToast(t().toastDeleted(ids.length));
              render();
            },
          });
        } else if (act === "dl-all-library") {
          startBatchDownload(SONGS.map((s) => s.id), "library");
        } else if (act === "toast-stats") {
          showToast("最近 7 天共听歌 12 次");
        } else if (act === "toast-new-pl") {
          showToast("演示环境：已有 1 个 Navidrome 歌单");
        } else if (act === "toast-mode") {
          showToast("列表循环");
        }
      });
    });

    const glowSeek = document.getElementById("glowSeek");
    if (glowSeek) {
      glowSeek.addEventListener("click", (e) => {
        e.stopPropagation();
        const rect = glowSeek.getBoundingClientRect();
        const ratio = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
        const song = songById(state.currentSongId);
        state.progress = ratio;
        state.lyricIndex = Math.min(song.lyrics.length - 1, Math.floor(ratio * song.lyrics.length));
        render();
      });
    }

    const twilightPage = document.getElementById("twilightPage");
    if (twilightPage) {
      twilightPage.addEventListener("click", (e) => {
        if (e.target === twilightPage || e.target.classList.contains("twilight-vinyl-stage")) {
          state.showPlayerControls = !state.showPlayerControls;
          render();
        }
      });
    }

    const searchInput = document.getElementById("searchInput");
    if (searchInput) {
      searchInput.addEventListener("input", (e) => {
        state.searchQuery = e.target.value;
        renderScreenOnly();
        const again = document.getElementById("searchInput");
        if (again) {
          again.focus();
          again.setSelectionRange(again.value.length, again.value.length);
        }
      });
    }

    const swBilingual = document.getElementById("swBilingualInApp");
    if (swBilingual) {
      swBilingual.addEventListener("change", () => {
        state.showBilingual = swBilingual.checked;
        render();
      });
    }
    const swHideCredit = document.getElementById("swHideCredit");
    if (swHideCredit) {
      swHideCredit.addEventListener("change", () => {
        state.hideCreditInfo = swHideCredit.checked;
      });
    }
    const swPauseHL = document.getElementById("swPauseHL");
    if (swPauseHL) {
      swPauseHL.addEventListener("change", () => {
        state.pauseHighlightCurrent = swPauseHL.checked;
      });
    }
  }

  // Persistent MiniPlayer & Dock events
  miniPlayer.addEventListener("click", (e) => {
    const actBtn = e.target.closest("[data-action]");
    if (actBtn) {
      e.stopPropagation();
      const act = actBtn.dataset.action;
      if (act === "toggle-play") togglePlay();
      else if (act === "prev-track") switchTrack(-1);
      else if (act === "next-track") switchTrack(1);
      return;
    }
    navigate("player");
  });

  bottomDock.addEventListener("click", (e) => {
    const btn = e.target.closest("[data-tab]");
    if (!btn) return;
    state.history = [];
    navigate(btn.dataset.tab, { replace: true });
  });

  // Inspector panel events
  routeGrid.addEventListener("click", (e) => {
    const btn = e.target.closest("[data-jump]");
    if (!btn) return;
    navigate(btn.dataset.jump);
  });

  function syncInspectorSegs() {
    document.querySelectorAll("#themeToggle button").forEach((b) => {
      b.classList.toggle("active", b.dataset.val === state.theme);
    });
    document.querySelectorAll("#langToggle button").forEach((b) => {
      b.classList.toggle("active", b.dataset.val === state.lang);
    });
  }

  document.getElementById("themeToggle").addEventListener("click", (e) => {
    const b = e.target.closest("button[data-val]");
    if (!b) return;
    state.theme = b.dataset.val;
    syncInspectorSegs();
    render();
  });

  document.getElementById("langToggle").addEventListener("click", (e) => {
    const b = e.target.closest("button[data-val]");
    if (!b) return;
    state.lang = b.dataset.val;
    syncInspectorSegs();
    render();
  });

  document.getElementById("toggleBilingual").addEventListener("change", (e) => {
    state.showBilingual = e.target.checked;
    render();
  });

  document.getElementById("toggleControls").addEventListener("change", (e) => {
    state.showPlayerControls = e.target.checked;
    render();
  });

  document.getElementById("btnSimPlay").addEventListener("click", togglePlay);
  document.getElementById("btnSimDownload").addEventListener("click", () => {
    navigate("albumDetail", { albumId: "chiling" });
    setTimeout(() => startBatchDownload(["chiling"], "album:chiling"), 200);
  });
  document.getElementById("btnSimReset").addEventListener("click", () => {
    cancelDownload();
    state.downloadedIds.clear();
    showToast("已恢复为 0 首本地下载");
    render();
  });

  render();
})();
