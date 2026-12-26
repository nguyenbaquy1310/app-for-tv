# TV-MUSIC-PLAYER – Dịch vụ cưới hỏi Sỹ Dương

## Tạo APK
1. Trên GitHub, tạo repository **TV-MUSIC-PLAYER** (nên chọn Private).
2. Giải nén, dùng GitHub Desktop đưa toàn bộ file lên nhánh `main` (nhớ cả thư mục ẩn `.github`).
3. Vào `app/src/main/assets/music/` > Add file > Upload files, tải 3 file MP3 (mỗi file dưới 25 MB) rồi Commit.
4. Tab Actions > lần chạy mới nhất > tải **TV-Music-Player-APK**, giải nén được `app-debug.apk`.

## Cài lên TV
Bật Tùy chọn nhà phát triển và gỡ lỗi trên TV, rồi chạy:

    adb connect <IP_TV>:5555
    adb install -r app-debug.apk

Hoặc chép APK vào USB và mở bằng trình quản lý file.

Tự mở khi bật TV (một số TV có thể vẫn chặn):

    adb shell appops set vn.syduong.tvmusic SYSTEM_ALERT_WINDOW allow

## Đổi nhạc
Thay file trong `assets/music` rồi build lại. Hoặc không cần build (tùy TV):

    adb push bai.mp3 /sdcard/Android/data/vn.syduong.tvmusic/files/music/

Khi thư mục này có nhạc, app chỉ dùng nhạc trong đó. Tắt hẳn app rồi mở lại.

## Cập nhật phiên bản
Bản debug mỗi lần build có thể khác chữ ký: nếu cài đè bị lỗi, gỡ app cũ trước.
Để có chữ ký cố định: tạo keystore, thêm Secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD`, rồi tạo GitHub Release (tag ví dụ `1.0.1`).

## Đổi logo
Thay `brand.png`, `icon.png`, `tv_banner.png` trong `app/src/main/res/drawable-nodpi/`.

## Chưa làm
Đồng bộ chính xác 2 TV, Web Dashboard, visualizer, chọn thư mục/USB, STOP/RESTART/MUTE trên màn hình.

## Kết nối Adafruit IO
1. Tại io.adafruit.com tạo 4 feed: `command`, `volume`, `tv1-status`, `tv2-status`.
2. Trên TV bấm **Kết nối server**, nhập Username, AIO Key, số TV (1 hoặc 2). Key chỉ lưu trên TV.
3. Điều khiển bằng điện thoại: tạo Dashboard trên Adafruit IO, thêm các Momentary Button vào feed `command`
   (PLAY, PAUSE, STOP, NEXT, PREVIOUS, RESTART, MUTE, UNMUTE; giá trị khi nhả để trống)
   và Slider 0–100 vào feed `volume`.

Gói miễn phí: 10 feed, 30 dữ liệu/phút.

## Nhập bằng điện thoại
Trên TV bấm **Kết nối server**. Điện thoại cùng Wi-Fi mở địa chỉ `http://IP-của-TV:8080` hiện trên màn hình,
nhập mã PIN, Username, AIO Key, số TV rồi bấm Lưu. Trang chỉ hoạt động khi hộp thoại đang mở.
Trang dùng HTTP (không mã hóa): chỉ nhập trong Wi-Fi tin cậy.
