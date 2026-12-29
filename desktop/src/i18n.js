'use strict';

/**
 * The hub's own words, in the language the user reads.
 *
 * Gettext style: every string in the renderer is written in English and is its own key, so a missing
 * translation falls back to exactly the text that was there before — a half-translated catalog can
 * never blank or break a screen. Vietnamese is the second catalog; adding a language is adding one
 * object here and nothing else.
 *
 * The catalog is shared: this file is `require`d by the main process (tray menu) and loaded as a plain
 * script by the dashboard (`<script src="../i18n.js">`), which is why it attaches itself to `window`
 * when no module system is present.
 *
 * Interpolation is `{name}` placeholders, filled from `vars` and never escaped by this file.
 */

const api = (() => {

const VI = {
  // --- navigation and shell ---
  'Alerts': 'Cảnh báo',
  'Alerts · {n}': 'Cảnh báo · {n}',
  'Notes': 'Ghi chú',
  'Settings': 'Cài đặt',
  'Guide': 'Hướng dẫn',
  'Spaces': 'Không gian',
  '{n} new': '{n} mới',
  '{n} spaces': '{n} không gian',
  '{n} waiting': '{n} đang chờ',

  // --- time ---
  '{n}s ago': '{n} giây trước',
  '{n}m ago': '{n} phút trước',
  '{n}h ago': '{n} giờ trước',
  '{n}d ago': '{n} ngày trước',

  // --- space list ---
  'Social accounts': 'Tài khoản mạng xã hội',
  'Mail accounts': 'Hộp thư',
  'AI accounts': 'Tài khoản AI',
  'Work & task panels': 'Bảng việc & nhiệm vụ',
  'No spaces yet': 'Chưa có không gian nào',
  ' · needs an address': ' · cần địa chỉ',
  ' · refused by the page': ' · trang từ chối',
  ' · watching': ' · đang theo dõi',
  'Open asks for the address first': 'Mở sẽ hỏi địa chỉ trước',
  'Watched': 'Đang theo dõi',

  // --- monitoring states ---
  'Not watched yet · press Open': 'Chưa theo dõi · bấm Mở',
  'Loading…': 'Đang tải…',
  'Watching · sign-in state not verified': 'Đang theo dõi · chưa xác minh đăng nhập',
  'Sign-in required · press Open': 'Cần đăng nhập · bấm Mở',
  'Connection lost · retrying': 'Mất kết nối · đang thử lại',
  'Monitoring stopped · press Open to resume': 'Đã dừng theo dõi · bấm Mở để tiếp tục',

  // --- space card ---
  'VIP: a waiting card in this space turns the bubble\'s badge red with white digits':
    'VIP: thẻ chờ trong không gian này làm badge bong bóng đỏ với chữ trắng',
  'needs an address': 'cần địa chỉ',
  'This space loads the desktop website': 'Không gian này tải bản web máy tính',
  'desktop site': 'web máy tính',
  'This space loads the mobile website, which fits this window': 'Không gian này tải bản web điện thoại, vừa với cửa sổ này',
  'mobile site': 'web điện thoại',
  ' · needs “{word}”': ' · cần “{word}”',
  'Watched every {n} min': 'Theo dõi mỗi {n} phút',
  '; only alerts when the page says “{word}”': '; chỉ cảnh báo khi trang có chữ “{word}”',
  'watching': 'đang theo dõi',
  'checked {ago}': 'kiểm tra {ago}',
  'never checked': 'chưa kiểm tra bao giờ',
  'no address set': 'chưa đặt địa chỉ',
  'slot': 'ô',
  ' · {n} title unread': ' · {n} tiêu đề chưa đọc',
  'Asleep: its sign-in and cookies are kept, the page itself was released to keep memory flat. Open wakes it.':
    'Đang ngủ: đăng nhập và cookie được giữ, trang được giải phóng để giữ bộ nhớ phẳng. Mở sẽ đánh thức.',
  'Tab-title events + website alerts; authentication and live delivery are not validated.':
    'Sự kiện tiêu đề tab + cảnh báo web; chưa xác minh đăng nhập và gửi tin trực tiếp.',
  'Open once to resume monitoring with saved session cookies.':
    'Mở một lần để theo dõi tiếp bằng cookie phiên đã lưu.',
  'Open': 'Mở',
  'Watch': 'Theo dõi',
  'Edit': 'Sửa',
  'Stop monitoring': 'Dừng theo dõi',
  'Delete this space and its saved login': 'Xóa không gian này và đăng nhập đã lưu',
  'Delete': 'Xóa',

  // --- spaces page ---
  'YOUR LITTLE INTERNET': 'KHÔNG GIAN NHỎ CỦA BẠN',
  'All your people.': 'Mọi người của bạn.',
  'One happy place.': 'Một nơi thật vui.',
  '{n} spaces · {social} social · {mail} mail · {ai} AI · {tasks} task · {watched} watched':
    '{n} không gian · {social} xã hội · {mail} thư · {ai} AI · {tasks} việc · {watched} theo dõi',
  '＋ Add': '＋ Thêm',
  'Social': 'Mạng xã hội',
  'Mail': 'Thư',
  'Tasks &amp; earnings': 'Việc &amp; thu nhập',
  'No spaces yet. Add one — a message account, an AI account or a task panel.':
    'Chưa có không gian nào. Thêm một cái — tài khoản nhắn tin, tài khoản AI hoặc bảng nhiệm vụ.',
  '<b>Desktop-only:</b> a watched space is re-read every {n} minutes (its own interval when set) and cards you when the page changes. This is the part the Android build cannot do, because a closed WebView gets no push. Watching compares the page title and body text (or your selector); readings and notification previews are not written to disk. Settings and opened-space ids are saved.':
    '<b>Chỉ trên máy tính:</b> không gian đang theo dõi được đọc lại mỗi {n} phút (hoặc khoảng riêng nếu đặt) và báo cho bạn khi trang đổi. Đây là phần bản Android không làm được, vì WebView đóng thì không nhận push. Theo dõi so sánh tiêu đề trang và chữ thân trang (hoặc bộ chọn của bạn); nội dung đọc và bản xem thông báo không ghi ra đĩa. Cài đặt và id không gian đã mở được lưu.',

  // --- notes page ---
  'Quick notes': 'Ghi chú nhanh',
  'Text and images · shared over your private Wi‑Fi': 'Chữ và ảnh · chia sẻ qua Wi‑Fi riêng của bạn',
  'Open a small chat-like notepad and write a note or attach an image. Android and desktop merge notes while both are online on the same private network.':
    'Mở một sổ ghi chú nhỏ kiểu chat và viết ghi chú hoặc đính kèm ảnh. Android và máy tính gộp ghi chú khi cả hai cùng online trong một mạng riêng.',
  'Open quick notes': 'Mở ghi chú nhanh',
  'Stop LAN sync': 'Dừng đồng bộ LAN',
  'Start LAN sync': 'Bật đồng bộ LAN',
  'Listening only on your private Wi‑Fi.': 'Chỉ lắng nghe trên Wi‑Fi riêng của bạn.',
  'Starting LAN listener…': 'Đang khởi động listener LAN…',
  'Pair code:': 'Mã ghép cặp:',
  'No private Wi‑Fi address found; connect to Wi‑Fi then refresh.': 'Chưa thấy địa chỉ Wi‑Fi riêng; hãy nối Wi‑Fi rồi tải lại.',
  '<b>Encrypted end-to-end.</b> Keep the code private; turn sync off to revoke it.':
    '<b>Mã hóa đầu-cuối.</b> Giữ mã riêng tư; tắt đồng bộ để thu hồi.',
  'LAN sync is off until you enable it. Notes stay on this computer.':
    'Đồng bộ LAN đang tắt cho đến khi bạn bật. Ghi chú nằm trên máy này.',
  'Recent notes': 'Ghi chú gần đây',
  '{sender} · {when}': '{sender} · {when}',
  '▧ Image attached': '▧ Có đính kèm ảnh',
  'No notes yet. Open Quick notes to add one.': 'Chưa có ghi chú. Mở Ghi chú nhanh để thêm.',

  // --- alerts page ---
  'Catch up.': 'Bắt kịp.',
  '{unread} unread · {total} total': '{unread} chưa đọc · {total} tổng',
  'Check watched pages now': 'Kiểm tra trang theo dõi ngay',
  'Mark all read': 'Đánh dấu đã đọc hết',
  'Clear': 'Dọn',
  'Nothing yet. Watched pages and web notifications land here.':
    'Chưa có gì. Trang theo dõi và cảnh báo web sẽ vào đây.',
  'Open {label}': 'Mở {label}',
  'Mark read': 'Đánh dấu đã đọc',

  // --- settings: appearance and language ---
  'Small tweaks': 'Điều chỉnh nhỏ',
  'Appearance': 'Giao diện',
  'Matches the Android palette.': 'Tông màu khớp bản Android.',
  'Language': 'Ngôn ngữ',
  'System': 'Theo hệ thống',
  'Light': 'Sáng',
  'Dark': 'Tối',

  // --- settings: bubble ---
  'Floating bubble': 'Bong bóng nổi',
  'One round bubble that stays exactly where you drop it, with its own centred space menu.':
    'Một bong bóng tròn nằm đúng chỗ bạn thả, kèm menu không gian riêng căn giữa.',
  'Stop bubble': 'Tắt bong bóng',
  'Start bubble': 'Bật bong bóng',
  'Size': 'Kích cỡ',
  'Transparency · {n}% see-through': 'Độ trong · nhìn xuyên {n}%',
  'Double-click the bubble': 'Nhấp đúp vào bong bóng',
  'Open the space menu': 'Mở menu không gian',
  'Open the last space I used': 'Mở không gian dùng lần cuối',
  'Open the dashboard': 'Mở bảng điều khiển',
  'Bubble picture': 'Ảnh bong bóng',
  'The picture the bubble wears': 'Ảnh bong bóng đang đeo',
  'Choose a picture…': 'Chọn một ảnh…',
  'Use the drawn face': 'Dùng khuôn mặt vẽ',
  "Cropped to a square and kept inside Bop's own settings file, so moving the original cannot break it. PNG, JPEG, WebP, BMP, GIF and SVG work.":
    'Ảnh được cắt vuông và giữ ngay trong tệp cài đặt của Bop, nên di chuyển ảnh gốc không làm hỏng. PNG, JPEG, WebP, BMP, GIF và SVG đều dùng được.',
  'Show the bubble over full-screen apps': 'Hiện bong bóng đè lên ứng dụng toàn màn hình',
  'Press the bubble anywhere and drag: it follows the pointer and stays exactly where you let go — any spot on the screen, including the middle of it, and only the screen edge moves it back. A press that does not travel is a click, so the space menu is as easy to open as before: one click opens it, a double-click does what the setting above says, and a right-click opens a quick menu.':
    'Nhấn vào bong bóng ở bất kỳ đâu và kéo: nó theo con trỏ và nằm đúng chỗ bạn thả — bất kỳ điểm nào trên màn hình, kể cả giữa màn hình, chỉ mép màn hình mới đẩy nó lại. Một cú nhấn không di chuyển là một cú nhấp, nên menu không gian vẫn dễ mở như trước: nhấp một lần để mở, nhấp đúp làm theo cài đặt trên, nhấp phải mở menu nhanh.',

  // --- settings: startup, tray, pages ---
  'Startup, tray &amp; background pages': 'Khởi động cùng máy, khay &amp; trang nền',
  'Bop is a monitor: it should already be listening before the first message arrives, and it should live in the tray instead of in your way.':
    'Bop là một trình theo dõi: nó nên sẵn sàng nghe trước khi tin đầu tiên đến, và nên nằm trong khay thay vì chắn ngang bạn.',
  'Starts with the computer': 'Khởi động cùng máy',
  'Does not start with the computer': 'Không khởi động cùng máy',
  'Pages run at full speed': 'Trang chạy hết tốc lực',
  'Pages are throttled': 'Trang bị tiết chế',
  'Quick hotkey is on': 'Phím tắt đang bật',
  'Quick hotkey is off': 'Phím tắt đang tắt',
  'The hotkey': 'Phím tắt',
  'shows or hides Bop from anywhere in Windows, macOS or Linux': 'hiện hoặc giấu Bop từ bất kỳ đâu trên Windows, macOS hoặc Linux',
  ' — ⚠ another application already owns that key, so it is not registered': ' — ⚠ ứng dụng khác đang giữ phím này nên chưa đăng ký được',
  'Press Ctrl+K (⌘+K) inside Bop to jump straight to any space by name.': 'Bấm Ctrl+K (⌘+K) trong Bop để nhảy thẳng tới không gian bất kỳ theo tên.',
  'Pages kept running at once': 'Số trang chạy cùng lúc',
  'All of them': 'Tất cả',
  '{n} pages': '{n} trang',
  'Disposable browser-cache budget': 'Ngân sách cache trình duyệt có thể xóa',
  'Start-up entry': 'Mục khởi động',
  'registered with Windows': 'đã đăng ký với Windows',
  'not registered': 'chưa đăng ký',
  'installed build only': 'bản cài đặt mới có',
  ' · portable copy': ' · bản di động',
  'Tray': 'Khay',
  'running — left-click shows or hides this window': 'đang chạy — nhấp trái hiện/giấu cửa sổ này',
  'not available on this system': 'hệ thống này không có',
  'Dashboard': 'Bảng điều khiển',
  'visible': 'đang hiện',
  'hidden; every space keeps listening': 'đang giấu; mọi không gian vẫn nghe',
  'Live pages': 'Trang đang chạy',
  'every opened space ({n} asleep)': 'mọi không gian đã mở ({n} đang ngủ)',
  '{n} at a time · {list}': '{n} mỗi lần · {list}',
  '{list} asleep': '{list} đang ngủ',
  'nothing asleep': 'không có gì ngủ',
  'Browser cache': 'Cache trình duyệt',
  ' · cleanup could not meet the budget': ' · dọn dẹp không đạt ngân sách',
  'Engine caches': 'Cache của engine',
  '{mb} MB reclaimed in {runs} sweep': 'giải phóng {mb} MB trong {runs} lần quét',
  '{mb} MB reclaimed in {runs} sweeps': 'giải phóng {mb} MB trong {runs} lần quét',
  'first sweep runs shortly after start-up': 'lần quét đầu chạy ngay sau khi khởi động',
  'Left-click the tray icon to bring the hub forward, or to put it away when it is already in front; right-click it for the bubble, the spaces, the start-up switch and Quit. Closing this window hides it and keeps every space listening — Quit is the only thing that stops them. A sign-in launch starts with the tray and the bubble only, so nothing opens over what you are doing.':
    'Nhấp trái biểu tượng khay để đưa hub lên, hoặc cất đi khi nó đang ở trước; nhấp phải để thấy bong bóng, các không gian, công tắc khởi động cùng máy và Thoát. Đóng cửa sổ này là giấu nó đi và mọi không gian vẫn nghe — chỉ Thoát mới dừng tất cả. Lần khởi động khi đăng nhập chỉ mở khay và bong bóng, nên không có gì chắn việc bạn đang làm.',
  'A page that is open but not looked at is the only part of Bop whose cost grows with use, so the pages above the limit go to sleep: the pane is closed, the space\'s own cookies, logins and watch readings stay on disk, and a watched space does not count against the limit at all — it is never put to sleep, because a sleeping page cannot be read. Opening a sleeping space — here, from the tray or from the bubble — wakes it, and the next launch starts with the pages you had open, first the hub and then one page at a time.':
    'Một trang đang mở nhưng không ai nhìn là phần duy nhất của Bop tốn thêm theo thời gian, nên các trang vượt hạn mức sẽ ngủ: khung trang đóng lại, cookie, đăng nhập và số liệu theo dõi của không gian vẫn nằm trên đĩa, và không gian đang theo dõi không hề tính vào hạn mức — nó không bao giờ bị cho ngủ, vì trang ngủ thì không đọc được. Mở một không gian đang ngủ — ở đây, từ khay hay từ bong bóng — sẽ đánh thức nó, và lần khởi động sau sẽ mở lại các trang bạn đã mở, hub trước rồi từng trang một.',
  'Full speed keeps each page\'s own timers and connections running while it sits in a background pane, which is what lets a chat page notice a message at all. A page that then believes it is on screen may show its own badge instead of a notification, so the tab title stays the primary source Bop reads. Switching it off restores the system default for a background tab: timers clamped to about one per second while the page is not being looked at.':
    'Chạy hết tốc lực giữ timer và kết nối của từng trang chạy tiếp cả khi nằm trong khung nền — đó là thứ để một trang chat kịp nhận ra tin nhắn. Một trang khi tưởng mình đang được nhìn có thể hiện badge riêng thay vì gửi thông báo, nên tiêu đề tab vẫn là nguồn chính Bop đọc. Tắt đi sẽ trả về mặc định của hệ thống cho tab nền: timer bị kẹt còn khoảng một lần mỗi giây khi không ai nhìn trang.',

  // --- settings: updates ---
  'Updates': 'Cập nhật',
  'Check for updates': 'Kiểm tra cập nhật',
  'Open download page': 'Mở trang tải về',
  'Bop checks the project\'s own release page and opens it in your browser. It never downloads or replaces a binary by itself — the builds are not code-signed yet, and an updater is how unsigned software usually gets replaced by something else.':
    'Bop kiểm tra trang phát hành chính thức và mở nó trong trình duyệt của bạn. Bop không bao giờ tự tải hay thay file chạy — các bản build chưa được ký số, và trình cập nhật chính là cách phần mềm chưa ký thường bị thay bằng thứ khác.',
  'Development build — releases are checked in packaged builds only.':
    'Bản phát triển — chỉ bản đóng gói mới kiểm tra phát hành.',
  'Could not check: {error}': 'Không kiểm tra được: {error}',
  'A newer version is ready: {version}. The download is on the release page.':
    'Đã có bản mới: {version}. Tải về tại trang phát hành.',
  'This is the latest release.': 'Đây là bản mới nhất.',
  'Not checked yet.': 'Chưa kiểm tra.',

  // --- settings: sound, notes, watching, sessions ---
  'Message sound': 'Âm thông báo',
  'Bop requests the operating system\'s short notification sound for each new detected signal. OS permissions, Focus Assist and mute still apply; a portable installation may have no working OS toast/sound.':
    'Bop xin hệ điều hành phát âm báo ngắn cho mỗi tín hiệu mới. Quyền của hệ điều hành, Focus Assist và tắt tiếng vẫn được tôn trọng; bản di động có thể không có toast/âm hệ thống.',
  'On': 'Bật',
  'Muted': 'Tắt tiếng',
  'Linked notes': 'Ghi chú liên kết',
  'A private, end-to-end encrypted connection lets your Android and desktop notes meet on the same Wi‑Fi. Images are supported. No cloud account or relay.':
    'Một kết nối riêng, mã hóa đầu-cuối cho phép ghi chú Android và máy tính gặp nhau qua cùng Wi‑Fi. Có hỗ trợ ảnh. Không cần tài khoản đám mây, không qua trung gian.',
  'Listening': 'Đang nghe',
  'Starting': 'Đang khởi động',
  'No private IPv4 address found': 'Chưa thấy địa chỉ IPv4 riêng',
  'Pairing token:': 'Token ghép cặp:',
  'LAN only · encrypted. Keep the token private.': 'Chỉ trong LAN · có mã hóa. Giữ token riêng tư.',
  'Watching': 'Theo dõi',
  'Re-read watched pages while Bop is running.': 'Đọc lại các trang theo dõi khi Bop đang chạy.',
  'Off': 'Tắt',
  'Check now': 'Kiểm tra ngay',
  'Pages are read, never reloaded, so a chat you are in the middle of is left alone. A read that fails (offline, logged out) is never reported as a change. Consecutive failures stretch the interval so a broken page is not hammered.':
    'Trang chỉ được đọc, không bao giờ tải lại, nên cuộc chat bạn đang dở không bị làm phiền. Lần đọc thất bại (mất mạng, bị đăng xuất) không bao giờ bị coi là thay đổi. Các lần hỏng liên tiếp sẽ kéo giãn khoảng kiểm tra để không hành hạ một trang hỏng.',
  'Sessions': 'Phiên',
  'Each space is a separate Chromium session — separate cookies, storage and cache.':
    'Mỗi không gian là một phiên Chromium riêng — cookie, storage và cache riêng.',
  'Clear {label}': 'Dọn {label}',
  'Clearing removes cookies and site storage for that space only. Other spaces stay signed in.':
    'Dọn sẽ xóa cookie và storage của riêng không gian đó. Các không gian khác vẫn đăng nhập.',

  // --- settings: app spaces ---
  'App spaces · parallel copies of Bop': 'App space · các bản Bop song song',
  'Every app space is a whole Bop of its own — its own spaces, saved logins, notes and settings — and two of them can run side by side, the way a parallel-space tool runs a second copy of an app next to the first. Opening Bop always lands straight inside the last app space you used.':
    'Mỗi app space là một Bop trọn vẹn — không gian, đăng nhập đã lưu, ghi chú và cài đặt riêng — và hai cái có thể chạy cạnh nhau, như cách công cụ parallel-space chạy bản thứ hai của một app bên cạnh bản đầu. Mở Bop luôn vào thẳng app space bạn dùng lần cuối.',
  'This window': 'Cửa sổ này',
  ' · the original profile, with everything it already had': ' · hồ sơ gốc, với tất cả những gì nó đã có',
  'The shortcut that opened Bop names an app space that no longer exists, so the last one used was opened instead.':
    'Lối tắt mở Bop chỉ tới một app space không còn tồn tại, nên app space dùng lần cuối đã được mở thay.',
  'Your app spaces': 'App space của bạn',
  'this window': 'cửa sổ này',
  'Switch': 'Chuyển',
  'Open beside': 'Mở cạnh bên',
  'Rename': 'Đổi tên',
  'Another app space': 'App space khác',
  'Work, Study, Side project…': 'Công việc, Học tập, Dự án phụ…',
  '＋ New app space': '＋ App space mới',
  'Switch closes this copy and reopens Bop inside the chosen app space; Open beside starts a second, independent Bop next to this one — its own tray icon, its own bubble, its own windows. Nothing crosses between app spaces: no cookie, no login, no note, no watch. Deleting an app space erases its whole profile and nothing else, and the Main app space is permanent because it is the profile this install has always had.':
    'Chuyển sẽ đóng bản này và mở lại Bop trong app space đã chọn; Mở cạnh bên khởi động một Bop thứ hai, độc lập cạnh bản này — biểu tượng khay riêng, bong bóng riêng, cửa sổ riêng. Không có gì đi qua lại giữa các app space: không cookie, không đăng nhập, không ghi chú, không theo dõi. Xóa một app space sẽ xóa toàn bộ hồ sơ của nó và không gì khác, và app space Main là vĩnh viễn vì đó là hồ sơ bản cài này luôn có.',
  'Rename {name}': 'Đổi tên {name}',
  'The name is what the tray, the window title and the switcher show. Two app spaces never share a name.':
    'Tên là thứ khay, tiêu đề cửa sổ và bộ chuyển đổi hiển thị. Hai app space không bao giờ trùng tên.',
  'Delete the {name} app space?': 'Xóa app space {name}?',
  'Its whole profile goes: every space inside it, every saved login, its notes and its settings.':
    'Toàn bộ hồ sơ của nó biến mất: mọi không gian bên trong, mọi đăng nhập đã lưu, ghi chú và cài đặt.',
  'Nothing else is touched. The app space you are in right now, and every other one, keeps its own profile exactly as it is.':
    'Không gì khác bị đụng tới. App space bạn đang ở, và mọi app space khác, giữ nguyên hồ sơ của mình.',
  'Delete for good': 'Xóa vĩnh viễn',

  // --- settings: diagnostics ---
  'Diagnostics': 'Chẩn đoán',
  'Bop': 'Bop',
  'Electron / Chromium': 'Electron / Chromium',
  'Platform': 'Nền tảng',
  'kernel': 'kernel',
  'Session prefix': 'Tiền tố phiên',
  'Settings file': 'Tệp cài đặt',
  'encrypted with the OS key store': 'đã mã hóa bằng key store của hệ điều hành',
  'NOT encrypted — this system offered no key': 'CHƯA mã hóa — hệ thống này không có khóa',
  'Spaces on disk': 'Không gian trên đĩa',

  // --- guide shell ---
  'The tiny manual.': 'Cẩm nang nhỏ.',
  'Everything useful, nothing in the way': 'Mọi thứ hữu ích, không gì vướng víu',
  'Bop is an independent hub, not an official client. A loaded page is not proof of authentication or message delivery. No tab-title marker or website event means no supported detection source; Bop does not invent one.':
    'Bop là hub độc lập, không phải client chính thức. Một trang được mở không chứng minh đã đăng nhập hay tin đã gửi. Không có dấu tiêu đề tab hay sự kiện web nghĩa là không có nguồn phát hiện được hỗ trợ; Bop không bịa ra nguồn nào.',

  // --- dialogs ---
  'A new little space': 'Một không gian nhỏ mới',
  'Pick what this space is for. Social accounts, mailboxes, AI accounts and task panels are kept in separate groups.':
    'Chọn mục đích của không gian này. Tài khoản mạng xã hội, hộp thư, tài khoản AI và bảng nhiệm vụ được xếp vào các nhóm riêng.',
  'Social account': 'Tài khoản mạng xã hội',
  'Mail account': 'Hộp thư',
  'AI account': 'Tài khoản AI',
  'Task / earning panel': 'Bảng việc / thu nhập',
  'One space is one mailbox. Add Gmail twice and sign in with a different Google account in each; every space keeps its own cookies, so the two mailboxes never share a session. Providers own their sign-in and may refuse an embedded browser — the space says so on its card and offers Open site in browser.':
    'Một không gian là một hộp thư. Thêm Gmail hai lần và đăng nhập hai tài khoản Google khác nhau; mỗi không gian giữ cookie riêng nên hai hộp thư không bao giờ dùng chung phiên. Nhà cung cấp nắm phần đăng nhập và có thể từ chối trình duyệt nhúng — không gian sẽ nói điều đó trên thẻ và đưa ra Mở trang trong trình duyệt.',
  'One space is one AI login. Add ChatGPT, Claude or Gemini twice and sign in with a different account in each — then switch by opening the space you want.':
    'Một không gian là một lần đăng nhập AI. Thêm ChatGPT, Claude hoặc Gemini hai lần và đăng nhập hai tài khoản khác nhau — sau đó chuyển bằng cách mở không gian bạn muốn.',
  'Cancel': 'Hủy',
  'Any other site': 'Trang web khác',
  'Paste the exact page you want this space to open. Its host — and only that host — is allowed inside the space.':
    'Dán đúng trang bạn muốn không gian này mở. Host của nó — và chỉ host đó — được phép ở trong không gian.',
  'Address': 'Địa chỉ',
  'Name': 'Tên',
  'My panel': 'Bảng của tôi',
  'Create': 'Tạo',
  'Use a full https address (http is only accepted for localhost).':
    'Dùng địa chỉ https đầy đủ (http chỉ chấp nhận cho localhost).',
  'Slot': 'Ô',
  'Service': 'Dịch vụ',
  'Group': 'Nhóm',
  'Which website the space loads': 'Không gian tải bản web nào',
  'Desktop site — the full website': 'Web máy tính — toàn bộ trang web',
  '(default)': '(mặc định)',
  'Mobile site — fits this window': 'Web điện thoại — vừa với cửa sổ này',
  'VIP — a waiting card here turns the bubble\'s badge red with white digits':
    'VIP — thẻ chờ ở đây làm badge bong bóng đỏ với chữ trắng',
  'Sign-in sites you allowed': 'Trang đăng nhập bạn đã cho phép',
  'Block this host again': 'Chặn lại host này',
  'These were granted one at a time when a sign-in page tried to open. Removing one blocks that host again; the next sign-in asks you instead of opening it.':
    'Những mục này được cho phép từng cái một khi trang đăng nhập muốn mở. Bỏ một mục là chặn lại host đó; lần đăng nhập sau sẽ hỏi bạn thay vì tự mở.',
  'Watch this page for changes': 'Theo dõi thay đổi của trang này',
  'Minutes between checks': 'Số phút giữa hai lần kiểm tra',
  'CSS selector (optional)': 'Bộ chọn CSS (không bắt buộc)',
  'Only card me when the page contains (optional)': 'Chỉ báo khi trang có chữ (không bắt buộc)',
  'available': 'available',
  'Stay quiet when the page contains (optional)': 'Im lặng khi trang có chữ (không bắt buộc)',
  'ads, sponsored': 'ads, sponsored',
  "Both phrases look at the page title and the watched text — your selector's matches, or the whole page if the selector is empty or matches nothing — and only the first 20 000 characters of it. On a whole-page watch, one ignored word anywhere on the page keeps the whole watch quiet.":
    'Cả hai cụm từ đều nhìn vào tiêu đề trang và phần chữ được theo dõi — phần khớp bộ chọn của bạn, hoặc toàn trang nếu bộ chọn trống hay không khớp gì — và chỉ 20 000 ký tự đầu. Khi theo dõi toàn trang, một từ bị bỏ qua ở bất kỳ đâu cũng làm cả lần theo dõi im lặng.',
  'If a sign-in page lives on another domain, Bop now asks before opening it and remembers your answer for this space only.':
    'Nếu trang đăng nhập nằm ở domain khác, Bop sẽ hỏi trước khi mở và chỉ nhớ câu trả lời cho riêng không gian này.',
  'Google and some identity providers block sign-in inside embedded browsers. Open the official home page in your system browser and start a fresh sign-in there; do not retry an old Google callback URL. That browser session will not sync into this Bop space.':
    'Google và một số nhà cung cấp định danh chặn đăng nhập trong trình duyệt nhúng. Hãy mở trang chính thức trong trình duyệt hệ thống và bắt đầu đăng nhập mới ở đó; đừng thử lại URL callback Google cũ. Phiên trình duyệt đó sẽ không đồng bộ vào không gian Bop này.',
  'Save': 'Lưu',
  'Reload page': 'Tải lại trang',
  'Open AI site in browser': 'Mở trang AI trong trình duyệt',
  'Open site in browser': 'Mở trang trong trình duyệt',
  'Clear session': 'Dọn phiên',
  'Hide space': 'Giấu không gian',
  'Delete space': 'Xóa không gian',
  'The site could not be opened in your browser.': 'Không mở được trang trong trình duyệt của bạn.',
  'Allow {host}?': 'Cho phép {host}?',
  '{label} is trying to open its {reason} on another site.': '{label} đang muốn mở {reason} trên một trang khác.',
  'sign-in page': 'trang đăng nhập',
  'Panels often sign in through Google, Microsoft or their own login domain. Allowing <b>{host}</b> lets this one space finish that sign-in with its saved cookies. It does not open that site for any other space, and you can remove the grant later in Edit.':
    'Các bảng thường đăng nhập qua Google, Microsoft hoặc domain đăng nhập riêng. Cho phép <b>{host}</b> để không gian này hoàn tất đăng nhập bằng cookie đã lưu. Nó không mở trang đó cho không gian nào khác, và bạn có thể gỡ quyền này trong Sửa.',
  'Page that asked': 'Trang đã hỏi',
  'Allow {host}': 'Cho phép {host}',
  "Don't allow": 'Không cho phép',
  'Delete {label}?': 'Xóa {label}?',
  'The space is removed for good, and its own browser session — cookies, cache and saved login — is erased.':
    'Không gian bị xóa vĩnh viễn, và phiên trình duyệt của nó — cookie, cache và đăng nhập đã lưu — bị xóa sạch.',
  'Only this space is touched. Use <b>Hide space</b> instead if you want it out of the list but keep its login for later.':
    'Chỉ không gian này bị đụng tới. Dùng <b>Giấu không gian</b> nếu bạn muốn nó khuất khỏi danh sách nhưng giữ đăng nhập để dùng sau.',
  'Watch {label}': 'Theo dõi {label}',
  'Bop re-reads this page and cards you when its text changes.': 'Bop đọc lại trang này và báo bạn khi chữ trên đó đổi.',
  'Watch this page': 'Theo dõi trang này',
  'Last checked {ago}.': 'Kiểm tra lần cuối {ago}.',
  'Not checked yet — the first reading never raises a card.': 'Chưa kiểm tra — lần đọc đầu không bao giờ tạo thẻ.',
  ' Last change {ago}.': ' Lần đổi cuối {ago}.',
  ' {n} failed read(s) in a row; the interval is stretched.': ' {n} lần đọc hỏng liên tiếp; khoảng kiểm tra được kéo giãn.',
  'Jump to a space': 'Nhảy tới không gian',
  'Type a name, a slot letter or an app. ↑ ↓ choose, Enter opens it.': 'Gõ tên, chữ ô hoặc tên app. ↑ ↓ chọn, Enter mở.',
  'Find': 'Tìm',
  'Account B, ChatGPT, mail…': 'Tài khoản B, ChatGPT, mail…',
  'No space matches that.': 'Không có không gian nào khớp.',
  'Site': 'Trang',

  // --- tray and bubble menus ---
  'Open Bop': 'Mở Bop',
  'Space menu': 'Menu không gian',
  'Stop the bubble': 'Tắt bong bóng',
  'Hide the bubble': 'Giấu bong bóng',
  'Show the bubble': 'Hiện bong bóng',
  'Hide the dashboard': 'Giấu bảng điều khiển',
  'No new alerts': 'Không có cảnh báo mới',
  '{n} new alert': '{n} cảnh báo mới',
  '{n} new alerts': '{n} cảnh báo mới',
  'Start Bop when I sign in': 'Khởi động Bop khi đăng nhập',
  'Start Bop when I sign in (installed app only)': 'Khởi động Bop khi đăng nhập (chỉ bản cài đặt)',
  'Quit': 'Thoát',
};

// The 14 guide essays and the cache note: same shape as the rest, kept apart so this file stays
// readable. The keys are taken straight from the renderer by the tooling, so they cannot drift.
Object.assign(VI, {
  "Bop measures the disposable caches of every space — its Chromium HTTP cache and the site's own offline (service-worker) caches, which one real profile measured at 270 MB in a single space — and removes least-recently-used entries when the selected budget is exceeded. Cookies, sign-ins, local storage and website data are preserved. Chromium does not offer a per-write disk quota, so a busy page can pass the budget temporarily until cleanup. The engine's own disposable caches — the compiled bytecode of the pages' scripts, GPU and shader caches — are the part that really grows: one measured profile held 1.1 GB of them. Bop keeps each of those to 64 MB and drops entries untouched for 14 days, once at start-up and then daily. The worst it costs is a page compiling its scripts again the next time it opens. Portable launch files are separately kept to one fixed unpack folder; abandoned old copies are swept.": "Bop đo các cache có thể xóa của từng không gian — cache HTTP Chromium và cache ngoại tuyến (service-worker) của chính trang đó, mà một hồ sơ thật đo được 270 MB trong một không gian — và loại các mục ít dùng nhất khi vượt ngân sách đã chọn. Cookie, đăng nhập, local storage và dữ liệu website được giữ nguyên. Chromium không có hạn mức đĩa theo từng lần ghi, nên một trang bận rộn có thể tạm vượt ngân sách cho tới khi dọn. Các cache dùng một lần của chính engine — bytecode đã biên dịch của script trang, cache GPU và shader — mới là phần thực sự phình: một hồ sơ thật giữ 1,1 GB. Bop giữ mỗi loại ở mức 64 MB và bỏ mục không đụng tới trong 14 ngày, một lần khi khởi động rồi mỗi ngày. Điều tệ nhất là trang phải biên dịch lại script lần mở sau. Các tệp khởi động bản di động được giữ riêng trong một thư mục unpack cố định; bản sao cũ bị bỏ rơi sẽ được quét.",
  "01 / Three kinds of space": "01 / Ba loại không gian",
  "A social space is a messaging account. An AI space is one login to ChatGPT, Claude or Gemini. A task space is a work or earning panel. They behave the same way — separate cookies, separate logins — but a task space is usually worth watching, because a study that opens while you are away can be gone in minutes.": "Không gian mạng xã hội là một tài khoản nhắn tin. Không gian AI là một lần đăng nhập ChatGPT, Claude hoặc Gemini. Không gian việc là bảng làm việc hoặc bảng thu nhập. Chúng hành xử như nhau — cookie riêng, đăng nhập riêng — nhưng không gian việc thường đáng theo dõi, vì một study mở ra khi bạn vắng mặt có thể biến mất trong vài phút.",
  "02 / Why watching works here": "02 / Tại sao theo dõi chạy được ở đây",
  "On the desktop a page keeps a live connection and its own notifications work, so Bop can also read a page again after you have walked away. The Android build cannot do this: a closed WebView receives no push, which is why it only reacts to notifications the phone already received.": "Trên máy tính, một trang giữ kết nối sống và thông báo của chính nó hoạt động, nên Bop cũng đọc lại được trang sau khi bạn rời đi. Bản Android không làm được điều này: WebView đóng thì không nhận push, đó là lý do nó chỉ phản hồi các thông báo mà điện thoại đã nhận.",
  "03 / What a watch card means": "03 / Một thẻ theo dõi nghĩa là gì",
  "The first reading of a page never creates a card — otherwise every newly watched page would fire one. After that, a card appears only when the page text actually changes. Whitespace-only differences are ignored, and a failed read (offline, signed out) is never reported as a change. Only the first 20 000 characters of the watched text are compared, so a change further down a long page is invisible to Bop.": "Lần đọc đầu của một trang không bao giờ tạo thẻ — nếu không thì mọi trang vừa bật theo dõi sẽ bắn một thẻ. Sau đó, thẻ chỉ xuất hiện khi chữ trên trang thực sự đổi. Khác biệt chỉ về khoảng trắng bị bỏ qua, và lần đọc thất bại (mất mạng, bị đăng xuất) không bao giờ bị coi là thay đổi. Chỉ 20 000 ký tự đầu của phần chữ theo dõi được so sánh, nên thay đổi sâu hơn dưới một trang dài sẽ vô hình với Bop.",
  "04 / Point the watch at the right part": "04 / Chỉ theo dõi đúng chỗ cần",
  "By default the whole page body is compared, which works but is noisy on a busy page. Put a CSS selector in the watch settings — for example #jobs, .studies, main — and only that part is compared. If the selector matches nothing, Bop quietly falls back to the whole body.": "Mặc định toàn bộ thân trang được so sánh — chạy được nhưng ồn trên trang đông đúc. Hãy đặt một bộ chọn CSS vào cài đặt theo dõi — ví dụ #jobs, .studies, main — và chỉ phần đó được so sánh. Nếu bộ chọn không khớp gì, Bop lặng lẽ quay về toàn thân trang.",
  "05 / Filter the noise with a phrase": "05 / Lọc ồn bằng một cụm từ",
  "A selector decides *where* Bop looks; a phrase decides *whether* a change is worth a card. Set “only card me when the page contains” to available and a board that reshuffles its own widgets stays silent until a study actually opens. Set “stay quiet when the page contains” to mute something that churns on its own. Both are plain, case-insensitive text, and both are optional. Both match against the page title and the watched text together — the selector’s matches, or the whole page when the selector is empty or matches nothing — and only the first 20 000 characters of it. So on a whole-page watch, one ignored word in a footer keeps the entire watch quiet; put a selector on the watch if you want the phrase to decide only about the part you care about.": "Bộ chọn quyết định Bop nhìn *đâu*; cụm từ quyết định một thay đổi có *đáng* một thẻ hay không. Đặt “chỉ báo khi trang có chữ” thành available và một bảng tự xáo trộn widget sẽ im lặng cho tới khi thực sự có study mở ra. Đặt “im lặng khi trang có chữ” để tắt tiếng thứ tự nhảy nhót. Cả hai đều là chữ thường, không phân biệt hoa thường, và đều không bắt buộc. Cả hai khớp với tiêu đề trang và phần chữ theo dõi gộp lại — các khớp của bộ chọn, hoặc toàn trang khi bộ chọn trống hay không khớp gì — và chỉ 20 000 ký tự đầu của nó. Vậy trên một lần theo dõi toàn trang, một từ bị bỏ qua ở chân trang cũng giữ cả theo dõi im lặng; hãy đặt bộ chọn nếu bạn muốn cụm từ chỉ quyết định về phần bạn quan tâm.",
  "06 / Notifications from each account": "06 / Thông báo từ từng tài khoản",
  "Open each space once. Bop listens to native tab-title updates independently of website notifications, and mirrors successful window.Notification events as a supplementary source. Only unread increases after the initial baseline alert; identical readings do not repeat. Titles expose an aggregate count or dot, not message IDs: unchanged counts, capped badges, already-read messages and per-conversation details cannot be reconstructed. Closing the interface keeps loaded sessions in the tray; Quit exits. Stop monitoring releases that space and keeps its cookies. OS notifications and sound obey OS permissions and Bop mute; portable Windows builds may lack working OS sound.": "Mở mỗi không gian một lần. Bop nghe cập nhật tiêu đề tab gốc độc lập với thông báo web, và nhân bản các sự kiện window.Notification thành công như một nguồn phụ. Chỉ số chưa đọc tăng sau mốc ban đầu mới cảnh báo; các lần đọc giống hệt không lặp lại. Tiêu đề chỉ lộ số tổng hoặc dấu chấm, không có id tin nhắn: số không đổi, badge bị cắt, tin đã đọc và chi tiết từng cuộc hội thoại không tái tạo được. Đóng giao diện vẫn giữ phiên đã tải trong khay; Thoát thì thoát hẳn. Dừng theo dõi giải phóng không gian đó và giữ cookie của nó. Thông báo và âm hệ thống tuân theo quyền của hệ điều hành và tắt tiếng trong Bop; bản Windows di động có thể thiếu âm hệ thống.",
  "07 / The tray, the bubble and starting with the computer": "07 / Khay, bong bóng và khởi động cùng máy",
  "Bop asks Windows to launch it at sign-in, so it is already listening when the first message arrives; Settings and the tray menu both switch that off, and a start-up launch opens only the tray icon and the bubble — nothing appears over your work. The tray is the way back in: left-click brings the hub forward or puts it away again, right-click offers the spaces, the bubble, the start-up switch and Quit. The bubble is on by default, wears a drawn smile until you give it a picture of your own in Settings, and moves with a press anywhere on it — it follows the pointer and stays exactly where you let go, with the screen edge as the only limit. A press that does not travel is a click, so one click opens the space menu, a double-click does whatever the setting says and a right-click opens a quick menu. Exactly one Bop runs per profile, so clicking the app again while it is already running simply shows the hub it already has.": "Bop xin Windows khởi động nó khi đăng nhập, nên nó đã sẵn sàng nghe khi tin đầu tiên đến; Cài đặt và menu khay đều tắt được, và lần khởi động khi đăng nhập chỉ mở biểu tượng khay và bong bóng — không có gì phủ lên việc bạn đang làm. Khay là đường về: nhấp trái đưa hub lên hoặc cất đi, nhấp phải đưa ra các không gian, bong bóng, công tắc khởi động cùng máy và Thoát. Bong bóng bật sẵn, đeo khuôn mặt vẽ cho tới khi bạn tự đặt ảnh trong Cài đặt, và di chuyển bằng cách nhấn vào bất kỳ đâu trên nó — nó theo con trỏ và nằm đúng chỗ bạn thả, chỉ mép màn hình là giới hạn. Một cú nhấn không di chuyển là một cú nhấp, nên nhấp một lần mở menu không gian, nhấp đúa làm theo cài đặt và nhấp phải mở menu nhanh. Mỗi hồ sơ chỉ chạy đúng một Bop, nên bấm app lần nữa khi nó đang chạy chỉ hiện hub sẵn có.",
  "08 / Fitting the screen": "08 / Vừa màn hình",
  "Bop gives every space a narrow pane on purpose, and a desktop website is designed for a wider one — which is where a page ends up with its own dialog half off the edge, close button included, and no way to dismiss it. So a *task panel* asks for the mobile website by default: the same dashboard, laid out for an arbitrary width — except UserTesting, whose mobile site only asks you to download its phone app, so it starts on the desktop site. A *messaging* space does the opposite, because the mobile site of these services is not their messages page: measured with the phone layout, tiktok.com/messages becomes the For You feed, web.whatsapp.com answers with a landing page, and so do Snapchat and Skype. Those pages cannot raise a message alert, so a social space loads the desktop site. Edit switches either way by hand, and switching reloads the page because the site picks its layout while serving it.": "Bop cố ý cho mỗi không gian một khung hẹp, còn trang web máy tính được thiết kế cho khung rộng hơn — đó là khi trang tự có hộp thoại lòi ra ngoài mép, nút đóng cũng vậy, và không cách nào tắt. Vì thế *bảng nhiệm vụ* mặc định hỏi bản web điện thoại: cùng bảng điều khiển đó, nhưng bố cục cho bề rộng tùy ý — trừ UserTesting, vì bản mobile của nó chỉ hiện lời nhắc tải ứng dụng điện thoại, nên nó mặc định mở bản web máy tính. Không gian *nhắn tin* làm ngược lại, vì bản mobile của các dịch vụ này không phải trang tin nhắn: đã đo với bố cục điện thoại, tiktok.com/messages thành trang For You, web.whatsapp.com trả về trang landing, Snapchat và Skype cũng vậy. Những trang đó không thể cảnh báo tin nhắn, nên không gian mạng xã hội tải bản web máy tính. Sửa cho phép đổi tay, và việc đổi tải lại trang vì trang chọn bố cục ngay khi phục vụ.",
  "09 / Staying on the right site": "09 / Ở đúng trang",
  "A space only stays on the hosts listed in its card. A link that leaves them is handed to your normal browser instead of being opened inside the space, and a card tells you when that happened. Plain http is refused except on localhost.": "Một không gian chỉ ở lại trên các host liệt kê trong thẻ của nó. Liên kết ra ngoài được đưa sang trình duyệt thường thay vì mở trong không gian, và thẻ sẽ báo khi điều đó xảy ra. http thuần bị từ chối trừ localhost.",
  "10 / What is stored": "10 / Những gì được lưu",
  "Space ids, labels, app choices, opened-space ids and watch settings, encrypted with the operating system’s own key store when one is available — Settings says so if it is not. Cookies and logged-in sessions live in Chromium’s profile for each space. Alerts are kept in memory only and are gone when Bop closes.": "Id không gian, nhãn, lựa chọn app, id không gian đã mở và cài đặt theo dõi, được mã hóa bằng key store của hệ điều hành khi có — Cài đặt sẽ nói rõ nếu không có. Cookie và phiên đăng nhập nằm trong profile Chromium của từng không gian. Cảnh báo chỉ nằm trong trí nhớ và mất khi Bop đóng.",
  "11 / Linked notes": "11 / Ghi chú liên kết",
  "Desktop and Android can share quick notes and images over the same private Wi‑Fi. Turn LAN sync on in Desktop Settings, keep both apps open on that network, and pair Android with the shown private address and token. Sync is end-to-end encrypted with a one-time random token, with no Internet relay or cloud storage. Anyone on your private network who gets the token can read the notes, so keep it private and stop sync to revoke it.": "Máy tính và Android có thể chia sẻ ghi chú nhanh và ảnh qua cùng một Wi‑Fi riêng. Bật đồng bộ LAN trong Cài đặt máy tính, giữ cả hai app mở trên mạng đó, và ghép cặp Android bằng địa chỉ riêng cùng token được hiển thị. Đồng bộ được mã hóa đầu-cuối bằng token ngẫu nhiên dùng một lần, không qua trung gian Internet hay lưu trữ đám mây. Bất kỳ ai trong mạng riêng của bạn lấy được token đều đọc được ghi chú, nên hãy giữ nó riêng tư và tắt đồng bộ để thu hồi.",
  "12 / Moving between sections and external bubbles": "12 / Chuyển giữa các phần và bong bóng ngoài",
  "Spaces, Alerts, Notes, Settings and Guide in the sidebar always switch, including while a space is open: the space steps aside and keeps running in the background pane, session and monitoring intact, so leaving it never needs the ✕. The Bop bubble opens Bop spaces and shows their pending alerts. It cannot accept or embed chat bubbles or windows owned by another application. There is no drag-in feature for external bubbles.": "Không gian, Cảnh báo, Ghi chú, Cài đặt và Hướng dẫn trong thanh bên luôn chuyển được, kể cả khi một không gian đang mở: không gian lùi lại và tiếp tục chạy trong khung nền, phiên và theo dõi còn nguyên, nên rời khỏi nó không cần dấu ✕. Bong bóng Bop mở các không gian Bop và hiện cảnh báo chờ của chúng. Nó không nhận hay nhúng bong bóng hay cửa sổ của ứng dụng khác. Không có tính năng kéo-thả bong bóng ngoài vào.",
  "13 / Honest limits": "13 / Giới hạn thành thật",
  "A watched space is only read while Bop is running — there is no background service that survives quitting the app. Reading a page cannot see a change that happened and reverted between two checks. Panels can change their layout, which can cause one noisy card; fix it by setting a narrower selector. And no site is scraped: only title and body text are compared, and no credentials or messages are extracted.": "Không gian theo dõi chỉ được đọc khi Bop đang chạy — không có dịch vụ nền nào sống sót sau khi thoát app. Đọc trang không thấy được thay đổi đã xảy ra rồi trở lại giữa hai lần kiểm tra. Các bảng có thể đổi bố cục, gây một thẻ ồn; khắc phục bằng bộ chọn hẹp hơn. Và không trang nào bị cào dữ liệu: chỉ tiêu đề và chữ thân trang được so sánh, không trích xuất tin nhắn hay thông tin đăng nhập.",
  "14 / AI accounts, side by side": "14 / Các tài khoản AI, cạnh nhau",
  "Add ChatGPT, Claude or Gemini once per account. Each AI space has its own cookies and storage, so accounts remain separate when the site supports sign-in inside an embedded browser. Google blocks OAuth in embedded browsers. Edit an AI space and choose Open AI site in browser to use the official site there; that browser session does not sync back into Bop. Bop does not spoof browser identity or copy authentication cookies.": "Thêm ChatGPT, Claude hoặc Gemini mỗi tài khoản một lần. Mỗi không gian AI có cookie và storage riêng nên các tài khoản vẫn tách biệt khi trang hỗ trợ đăng nhập trong trình duyệt nhúng. Google chặn OAuth trong trình duyệt nhúng. Sửa một không gian AI và chọn Mở trang AI trong trình duyệt để dùng trang chính thức ở đó; phiên trình duyệt đó không đồng bộ ngược vào Bop. Bop không giả mạo định danh trình duyệt, không sao chép cookie xác thực.",
});

Object.assign(VI, {
  // --- cache policy ("nothing is kept after Bop closes")
  'Clear caches now': 'Xoá cache ngay',
  'Nothing kept': 'Không giữ gì',
  '{mb} MB cleared just now': '{mb} MB vừa được xoá',
  'every cache is thrown away when Bop closes': 'mọi cache đều bị xoá khi Bop đóng',
  '{n} page': '{n} trang',
  "Bop keeps no cache after it closes. On the way out it empties every disposable cache — the Chromium HTTP cache and the sites' own offline (service-worker) caches through the engine's own APIs, and the engine's files on disk: the compiled bytecode of the pages' scripts, GPU and shader caches — for this app space and the others beside it. While Bop runs, those same caches are working memory and stay capped: the budget chosen above per space, 64 MB per engine directory, and anything untouched for 14 days goes. Cookies, sign-ins, local storage and website data are preserved in every one of these steps. The one cost is stated plainly: the first time a page opens in a new session it compiles its scripts again, and a cleared site page may fetch its bytes again. Portable launch files are separately kept to one fixed unpack folder; abandoned old copies are swept.":
    'Bop không giữ cache nào sau khi đóng. Trên đường thoát, nó xoá sạch mọi cache có thể tái tạo — HTTP cache của Chromium và bộ nhớ ngoại tuyến (service worker) của các trang qua API gốc của engine, cùng file của engine: bytecode đã biên dịch của script trang, cache GPU và shader — cho app space này và các app space bên cạnh. Trong khi Bop chạy, các cache đó là bộ nhớ làm việc và bị chặn trần: ngân sách đã chọn ở trên cho mỗi không gian, 64 MB cho mỗi thư mục của engine, và mọi thứ quá 14 ngày không đụng tới đều bị xoá. Cookie, đăng nhập, local storage và dữ liệu website được giữ nguyên trong mọi bước này. Cái giá duy nhất được nói thẳng: lần đầu một trang mở trong phiên mới, nó phải biên dịch lại script, và trang vừa bị xoá cache có thể tải lại dữ liệu. Các file chạy portable được giữ riêng trong một thư mục giải nén cố định; bản sao cũ bị bỏ lại sẽ được dọn.',
});

Object.assign(VI, {
  // --- multi-live grid ("Đa Live") and the email vault — Bop 2.5.0 ---
  'Live': 'Đa Live',
  'Vault': 'Két mật khẩu',
  'MULTI-LIVE · BOP 2.6.2': 'ĐA LIVE · BOP 2.6.2',
  'Four lives at once.': 'Bốn live cùng lúc.',
  'TikTok · YouTube · Facebook · any page · HLS/DASH. Each tile plays the official page itself — no stream is ever extracted.':
    'TikTok · YouTube · Facebook · trang web bất kỳ · HLS/DASH. Mỗi ô phát chính trang gốc — không bao giờ trích xuất luồng.',
  'Auto (from link)': 'Tự nhận diện từ link',
  'Any web page': 'Trang web bất kỳ',
  'Live link or share link': 'Link LIVE hoặc link chia sẻ',
  'Label (optional)': 'Tên (tuỳ chọn)',
  '＋ Add & start': '＋ Thêm & mở',
  'Pasting a link picks its platform; a choice you make here wins from then on.':
    'Dán link là tự chọn nền tảng; chọn tay ở đây thì từ sau lựa chọn tay được giữ.',
  'Empty tile · paste a link below': 'Ô trống · dán link bên dưới',
  'Tile {n}': 'Ô {n}',
  'Start': 'Mở',
  'Stop': 'Tắt',
  'Reload': 'Tải lại',
  'Sign in': 'Đăng nhập',
  'Muted · press for sound': 'Đang tắt tiếng · bấm để bật',
  'Sound on · press to mute': 'Đang phát tiếng · bấm để tắt',
  'Maximise': 'Phóng to',
  'Back to grid': 'Về lưới',
  'Remove': 'Xoá',
  'Stopped · press Start to load the page': 'Đã tắt · bấm Mở để tải trang',
  'Loading…': 'Đang tải…',
  'Sign-in needed · press Sign in': 'Cần đăng nhập · bấm Đăng nhập',
  'The page failed to load.': 'Không tải được trang.',
  'Live page loaded · playback not verified': 'Đã tải trang LIVE · không kiểm chứng được phát',
  'Page loaded · live status not verified': 'Trang đã tải · không kiểm chứng được trạng thái LIVE',
  'All four tiles are in use. Remove one first.': 'Cả 4 ô đang dùng. Hãy xoá bớt một ô.',
  'Saved tiles come back after a restart as slots only — nothing loads until you press Start. Sound stays off per tile until you turn it on.':
    'Sau khi khởi động lại, các ô chỉ hiện danh sách — không tải gì cho tới khi bạn bấm Mở. Âm thanh mỗi ô vẫn tắt cho tới khi bạn bật.',
  'THE VAULT · BOP 2.6.2': 'KÉT MẬT KHẨU · BOP 2.6.2',
  'Your email passwords, sealed.': 'Mật khẩu email của bạn, được niêm.',
  'Sealed with this PC\u2019s own key store before the disk ever sees them. Nothing is sent anywhere.':
    'Được mã hoá bằng khoá của chính máy này trước khi chạm đĩa. Không gửi đi đâu cả.',
  'Email': 'Email',
  'Password': 'Mật khẩu',
  'Note (optional)': 'Ghi chú (tuỳ chọn)',
  'Save': 'Lưu',
  'Reveal': 'Hiện',
  'Hide': 'Ẩn',
  'Copy password': 'Sao chép mật khẩu',
  'Nothing here yet. Save an email and its password above.': 'Chưa có gì. Lưu email và mật khẩu ở trên.',
  'The trade-off, stated plainly: the key never leaves this PC and there is no recovery. Change PC or Windows account and these entries cannot be decrypted \u2014 you re-enter them instead of anyone being able to open them for you.':
    'Đánh đổi nói thẳng: khoá không rời máy này và không có khôi phục. Đổi máy hay đổi tài khoản Windows là không giải mã được — bạn nhập lại, thay vì ai đó có thể mở giúp bạn.',
});

const catalogs = { en: {}, vi: VI };

let current = 'en';

/**
 * The language in force. `system` follows the browser's own locale and lands on English anywhere it is
 * not Vietnamese — the catalog is the only place a language is ever added.
 */
function resolve(language, browserLanguage) {
  const tag = String(language || 'system');
  if (tag === 'system') return String(browserLanguage || '').toLowerCase().startsWith('vi') ? 'vi' : 'en';
  return catalogs[tag] ? tag : 'en';
}

function setLanguage(language, browserLanguage) {
  current = resolve(language, browserLanguage);
  return current;
}

/** One string in the current language. `{name}` placeholders are filled from `vars`; nothing is escaped. */
function t(text, vars) {
  const catalog = catalogs[current] || {};
  let out = Object.prototype.hasOwnProperty.call(catalog, text) ? catalog[text] : text;
  if (vars) {
    for (const [key, value] of Object.entries(vars)) out = out.split(`{${key}}`).join(String(value));
  }
  return out;
}

return { catalogs, resolve, setLanguage, t, get language() { return current; } };
})();

// The dashboard loads this as a plain script; the main process requires it. Everything above lives
// inside the IIFE on purpose: as a plain script this file would otherwise leak `t`, `setLanguage` and
// the rest into the page's global scope, and one name collision there is a SyntaxError that kills the
// whole script sharing it — which is exactly how `app.js` once failed to load at all.
if (typeof window !== 'undefined') window.bopI18n = api;
if (typeof module !== 'undefined' && module.exports) module.exports = api;