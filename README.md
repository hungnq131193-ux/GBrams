# GBrams

<p align="center">
  <strong>Dự án nghiên cứu tích hợp & tuỳ biến giao diện bàn phím Android (Gboard × Brams 3D × LiquidGlass × Của tôi)</strong><br>
  <em>Miễn phí 100% · Không quảng cáo · Không thu thập dữ liệu · Không chạy ngầm</em>
</p>

<p align="center">
  <a href="https://github.com/hungnq131193-ux/GBrams/releases"><img src="https://img.shields.io/badge/Version-1.4.8-5856D6" alt="Version 1.4.8"></a>
  <img src="https://img.shields.io/badge/Android-10%2B%20(API%2029%E2%80%9336)-3DDC84?logo=android&logoColor=white" alt="Android 10+">
  <img src="https://img.shields.io/badge/Arch-arm64--v8a%20(16KB%20Aligned)-007AFF" alt="arm64-v8a 16KB Aligned">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT%20(Original%20Code)-34C759" alt="MIT License"></a>
  <a href="#-ủng-hộ-tác-giả--trạm-tiếp-caffeine"><img src="https://img.shields.io/badge/Donate-MBBank%20VietQR-FF9500" alt="MBBank VietQR"></a>
</p>

---

## Giới thiệu

**GBrams** là dự án thử nghiệm tích hợp kỹ thuật (mod cá nhân phi thương mại) kết hợp nhân xử lý đa ngôn ngữ của **Gboard** với bốn chế độ hiển thị độc lập (**Brams 3D**, **LiquidGlass**, **Gboard gốc** và **Của tôi**), nhân gõ Tiếng Việt C++ tự học thói quen theo thời gian thực và nhập liệu giọng nói **AI Rambler** — tất cả được hợp nhất trong một trung tâm cài đặt Tiếng Việt duy nhất thiết kế theo chuẩn **Apple Human Interface Guidelines (HIG)** mượt 120Hz.

Dự án phục vụ mục đích học tập, nghiên cứu kiến trúc `InputMethodService` trên Android, tối ưu hoá đồ hoạ thời gian thực và trải nghiệm gõ Tiếng Việt cá nhân. Xem lịch sử cập nhật chi tiết qua từng phiên bản tại [`CHANGELOG.md`](CHANGELOG.md).

---

## Điểm nổi bật về kỹ thuật

### 1. Kiến trúc 4 chế độ giao diện độc lập (`Brams` · `Liquid` · `Gboard` · `Của tôi`) & `Phím trống`
- **Bàn phím cơ 3D (`Brams Engine`)**: Mô phỏng vật lý phím cơ 3D với **236 chủ đề** (22 bộ sưu tập), **18 dáng nắp phím**, **83 mẫu nắp phím 3D tuỳ chỉnh** (gắn cho `Shift`, `?123`, `Enter`, `Xoá`), lò xo đàn hồi, hiệu ứng sập nắp phím khi mở và khung bàn phím xem trước trực tiếp 4–5 hàng ngay trong Cài đặt.
- **Kính lỏng quang học (`LiquidGlass Engine`)**: Tích hợp lớp khúc xạ thấu kính lồi và làm mờ nền thời gian thực với 8 thanh trượt thông số quang học (hỗ trợ cả phần cứng **Honor MagicOS** lẫn **Universal Blur / `RenderEffect`** trên các thiết bị Android phổ thông) kèm ánh sáng LED RGB xuyên mặt kính.
- **Giao diện nguyên bản (`Gboard Stock` + `GboardPatches` + LED RGB 3 lớp)**: Giữ trọn phong cách Material 3 / Silk tinh gọn (**Theo hệ thống**, **Sáng**, **Tối**, **Viền phím** chuẩn không vệt sáng giả, **Cỡ chữ trên phím `75%–130%`**, màu linh hoạt Android 12+), tích hợp trọn bộ **GboardPatches** (9 kiểu hiệu ứng nhấn phím, 6 chế độ màu phím, 5 kiểu chuyển động phím + chuyển động trên thanh gợi ý, bảng màu tùy chỉnh 4 ô, sắp xếp thứ tự tab `Emoji · GIF · Nhãn dán · Emoticon · Ký hiệu mở rộng`) đồng thời tương thích song song 100% với **13 chế độ đèn LED RGB** căn khít toạ độ mặt phím thực tế và bán kính viên thuốc `50%` cho phím `?123` / `Enter (✓)`.
- **Ảnh nền cá nhân hoá (`Của tôi / GBramsMineTheme`)**: Chọn ảnh bất kỳ từ thư viện máy kèm trình **kéo di chuyển, kéo 4 góc hoặc dùng 2 ngón tay mở rộng · thu gọn khung bàn phím trực tiếp trên ảnh (`33%–100%`)**, chuyển đổi linh hoạt **`Phím nổi 3D`** / **`Phím phẳng`**, hệ thống **Chống chìm ký tự trên nền ảnh** (tự đo độ sáng vùng ảnh đã cắt để chọn chữ sáng/tối, viền bóng nổi rõ ký tự kể cả khi phím trong suốt `0%`, làm dịu nền `0%–75%`, làm mờ nền `0%–100%`), căn chính giữa tuyệt đối ký tự & biểu tượng trên mặt phím và loại bỏ hoàn toàn đèn LED RGB để giữ trọn màu sắc ảnh cá nhân.
- **Đổi màu phím nhấn thông minh & Phím trống (`Blank Keys`)**: Hỗ trợ lấy màu nhấn trực tiếp từ biểu tượng **ứng dụng đang mở** (`Theo chủ đề` · `Ứng dụng` · `Tự chọn`) và công tắc **Phím trống** ẩn sạch 100% ký tự/biểu tượng trên cả 4 giao diện (vẫn giữ nguyên thanh gợi ý từ, thanh công cụ và bảng Emoji / Bảng nhớ tạm).
- **Giao diện cài đặt kính nước** (`v1.4.8`): thẻ kính trong bẻ cong nền tổ ong và dải sóng màu, thanh dưới khúc xạ danh sách cuộn phía sau.
- **Liquid không nháy khi dùng bảng Emoji** (`v1.4.8`): màu kính và chữ giữ nguyên khi mở bảng Emoji và khi quay lại bàn phím chữ.
- **Không còn thông báo bút cảm ứng** (`v1.4.8`): bỏ hộp giới thiệu và các thông báo nổi về viết tay bằng bút.
- **Màn hình Công cụ cùng giao diện** (`v1.3.8`): các ô trên màn hình mở từ nút công cụ (Ẩn danh, Tách bàn phím, Một tay, Nổi…) dùng màu phím, chữ và biểu tượng của chủ đề đang dùng ở chế độ **Brams** và **Của tôi**, không còn ô xám Gboard gốc.
- **Ký tự phụ gọn & phím dấu phẩy đủ emoji** (`v1.4.1`): số và ký hiệu ở góc phím **Brams** cùng cỡ nhỏ như Liquid và Gboard, phím dấu phẩy hiện emoji ở trên, `,` ở dưới; chọn nhấn giữ phím chữ để nhập `Tắt` · `Số` · `Số & ký hiệu` trong một hàng cài đặt.
- **Chế độ một tay đúng trên cả 4 giao diện** (`v1.4.2`): khung phím, đèn LED, hiệu ứng nhấn và bộ sửa lỗi gõ bám đúng phím khi bàn phím được thu nhỏ về một bên.

### 2. Nhân gõ Tiếng Việt C++, Bàn phím Tiếng Nhật & Tiếng Hàn chuẩn Gboard (`v1.3.3`)
- **Đầy đủ kiểu gõ Tiếng Việt, 5 bố cục Tiếng Nhật & 3 bố cục Tiếng Hàn chuẩn Gboard**: Hỗ trợ dùng cố định **1 ngôn ngữ** hoặc xoay vòng **nhiều ngôn ngữ** (44+ ngôn ngữ tích hợp & thêm mã quốc tế), chuyển nhanh Tiếng Việt `Telex` · `Telex đơn giản` · `VNI` (tự bật hàng phím số khi chọn `VNI`), bỏ dấu tự do, đặt dấu kiểu mới (`oà, uý`), bật/tắt nhanh **Telex tốc ký phụ âm kép (`cc=ch, kk=kh`)** ngay tại tab **Bàn phím** lẫn đầu trang **Ngôn ngữ & Kiểu gõ**, gõ nhanh phụ âm đầu/cuối; tích hợp trọn vẹn bàn phím **Tiếng Nhật (`ja-JP`)** chuẩn Gboard mặc định gõ **`QWERTY` (Romaji → Hiragana / Kanji)** kèm đủ 5 bố cục (`QWERTY` · `12 phím Kana Flick` · `Godan` · `50 âm` · `Viết tay`) và bàn phím **Tiếng Hàn (`ko-KR`)** đủ 3 bố cục chuẩn Gboard gốc (**`2-Bulsik 두벌식`** · **`Đơn âm 단모음`** · **`10 phím 천지인`**).
- **Giữ đúng ngôn ngữ đang dùng** (`v1.4.7`): khởi động lại máy hay dọn bộ nhớ, bàn phím vẫn mở ra đúng ngôn ngữ vừa chuyển bằng phím địa cầu hoặc vuốt phím cách.
- **Học thói quen thời gian thực & Tự sửa theo ngữ cảnh cá nhân**:
  - Ghi nhận từ vựng và cặp từ ngữ cảnh (`N-gram` + đường cong lãng quên `format 402`) vào `UserHistoryDictionary` khi nhấn `Space`, không cần chờ dấu chấm câu hay đóng bàn phím. Từ gõ thường **chờ 25 giây** rồi mới được ghi: từ bị xoá, hoàn tác tự sửa hay bị thay bằng cụm có dấu trong khoảng đó được bỏ qua hoàn toàn, nên từ gõ sai không lọt vào thói quen; từ chọn tay trên thanh gợi ý được học ngay (`v1.3.7`).
  - Thói quen đã học được lưu thật sự xuống máy (từ điển dạng thư mục, bản dự phòng `.bak`), giữ nguyên qua cập nhật, khởi động lại và **Sao lưu & Khôi phục** (`v1.3.5`).
  - Tự động tách biệt mốc đầu câu (`BOS`) khi nhấn **Gửi** trong ứng dụng trò chuyện (Telegram, Messenger, SMS) để không ghép nhầm cặp từ giữa hai tin nhắn khác nhau.
  - Kết hợp trực tiếp điểm từ điển thói quen cá nhân kèm đối sánh phím lân cận (`ProximityInfo`) vào quyết định tự động sửa khi bấm `Space`, tự học luật **xoá-gõ-lại** (`đag → xoá → đang`) áp dụng cho **mọi câu sau đó**, kể cả từ lạ không dấu và khi sửa sau dấu chấm (`v1.3.7`, xem trong **Đã học › Tự sửa**), tự nâng dấu trọn cụm từ ghép Tiếng Việt theo ngữ cảnh (`cam on` → `cảm ơn`), bảo vệ cụm từ tiếng Anh song ngữ (`go on`, `market`, `wifi`).
  - **Xoá 2 bước sau tự sửa** (`v1.3.6`): lần 1 chỉ xoá dấu cách/dấu câu sau từ đã sửa, lần 2 trả lại từ gõ gốc và giữ nó; nếu sau đó xoá luôn từ gốc thì bàn phím quên nó (tuỳ chọn **Xoá 1 lần là hoàn tác tự sửa** để dùng kiểu cũ).
- **Tự động sửa chắc tay hơn** (`v1.4.6`): chỉ sửa khi từ cách từ đúng một lỗi gõ; `Vừa phải` chỉ sửa lỗi chắc chắn, `Linh hoạt` sửa rộng hơn, `Tắt` không sửa gì; giữ nguyên từ lóng, tên riêng và chữ viết hoa bên trong.
- **Chạm sửa dấu từ cũ, Tự tách từ dính, Tắt tự sửa độc lập & Gõ tắt nâng cao**: Hỗ trợ chạm hoặc xoá dấu cách để sửa tiếp thanh điệu âm tiết vừa gõ (`VietIme.pass` Re-Composing không gạch chân), khử lặp 3 phím (`deeepseek` → `deepseek`, `cofffee` → `coffee`), giữ từ viết tắt phụ âm đầu (`Qtrọng`, `bthường`), tự tách từ dính dấu cách (`Viterbi`: `xinchao` → `xin chào`), khoá tuyệt đối không tự nhảy sang từ gợi ý khi tắt **Tự động sửa từ**, nhận diện thông minh **Email & Định danh cá nhân** (`Email`, `SĐT`, `CCCD`, `CMND`, `MST`, `Hộ chiếu`, `STK`) và bộ **Gõ tắt** 3 chế độ hỗ trợ cả từ tắt 1–2 ký tự lẫn số kết hợp chữ (`Oh`, `00h`, `s1`, `k`, `@gm`...), tự viết hoa theo từ tắt (`nc` → `nói chuyện`, `Nc` → `Nói chuyện`, `NC` → `NÓI CHUYỆN`, `v1.3.8`). Gõ đè lên đoạn bôi đen rồi bấm `Shift` không còn làm hiện lại chữ cũ (`v1.3.9`). Dấu cách được nối thẳng vào từ đang soạn thay vì xoá rồi ghi lại từ, nên các ứng dụng nhắn tin xử lý vùng soạn kém không còn hiện vệt trắng nhấp nháy sau mỗi lần bấm Cách (`v1.4.0`), và mặc định không còn **gạch chân đỏ** dưới từ tiếng Việt trong các ứng dụng (bật lại trong **Gõ thông minh & Sửa lỗi**, `v1.3.8`).

### 3. Nhập liệu giọng nói `AI Rambler`, Âm thanh cơ học `0ms` & Cử chỉ phím cách
- **Nhập giọng nói Gboard gốc (3 chế độ: `Tiêu chuẩn` · `Nâng cao` · `AI Rambler`)**: Mặc định kích hoạt **`Nâng cao`** (`NewS3` / `libdictation_jni.so`) giúp chữ chạy ra trực tiếp theo thời gian thực ngay trong lúc đang nói mà không cần bấm OK, đồng thời giữ trọn chế độ **`AI Rambler`** (thanh công cụ AI nổi, lọc từ thừa, ra lệnh giọng nói), tự chuyển ngôn ngữ Việt – Anh khi nói, tắt tiếng bíp Micro và đồng bộ thu âm qua **Micro Bluetooth**.
- **Nâng cấp `AI Rambler`** (`v1.4.4`): dịch câu vừa nói sang 15 thứ tiếng (chung hoặc theo ứng dụng, có nút `Bản gốc`), tự thử lại khi mạng yếu, sửa đoạn đang bôi đen bằng giọng nói, phong cách viết và từ riêng, bung gõ tắt sau khi nói, nói "gửi đi" để gửi tin, 3 kiểu sóng âm.
- **Dịch có máy chủ dự phòng & Công cụ viết tự kiểm tra** (`v1.4.4`): tự đổi địa chỉ khi máy chủ dịch lỗi hoặc giới hạn lượt; `Dùng văn bản này` không còn làm tắt ứng dụng, tự ghi chữ và kiểm tra lại.
- **Âm thanh 14 dòng switch cơ học (`0ms`) & Động cơ rung Brams**: Xử lý qua `SoundPool` FastMixer tách biệt nhịp nhấn xuống và nhả phím (**231 mẫu âm WAV** căn lề 4-byte không nén), kết hợp đường cong tần số – biên độ rung đặc trưng theo từng dòng switch.
- **Điều khiển con trỏ & bàn di chuột 2 chiều trên phím cách**: Vuốt ngang nhanh để đổi ngôn ngữ hoặc trượt thước con trỏ theo từng ký tự (không gợn vệt sóng dư sau khi bấm cách), nhấn giữ `350ms` mở bàn di chuột 2 chiều toàn bàn phím. Phím cách ở **bàn phím tách đôi** (màn hình gập / máy tính bảng) nhận đủ nắp phím, hiệu ứng nhấn và vuốt con trỏ trên cả 4 chế độ giao diện (`v1.3.6`).
- **Vuốt hàng phím số để mở hàng emoji hay dùng** (`v1.3.6`): vuốt ngang trên hàng số `1–0` để đổi sang hàng emoji dùng nhiều nhất, vuốt lần nữa để về hàng số.
- **Bảng Emoji gọn** (`v1.4.3`): ẩn sẵn hàng `Ghép biểu tượng cảm xúc`, bật lại được trong Cài đặt › Bàn phím › Emoji, Nhãn dán & GIF.

### 4. Trung tâm cài đặt thống nhất & Tiết kiệm pin tuyệt đối (`Zero-Background`)
- **Một giao diện cài đặt duy nhất**: Toàn bộ 4 phân mục chính (**Giao diện** · **Cảm giác gõ** · **Ánh sáng** · **Bàn phím**), thanh **Tìm kiếm nhanh không dấu Tiếng Việt** cho hơn 45 chức năng, trình quản lý **Bảng nhớ tạm thông minh** (tắt tự xoá sau 1 giờ, mặc định giữ gọn 10 mục gần nhất `10/20/30/50`, tạo mẫu ghim cố định `+`, tìm kiếm, lọc & sao lưu) kèm **bảng nhớ tạm dạng thẻ 3 tab `Ghi chú` · `Bảng nhớ tạm` · `Gõ tắt`** ngay trên bàn phím (`v1.3.5`), công tắc **Hiện ký tự phụ trên phím**, **Máy tính thanh gợi ý** & **Tự đề xuất Dịch khi sao chép ngoại ngữ** đồng bộ 100% bảng màu chủ đề, **Thói quen đã học** (chạm xem chi tiết & xoá lẻ từng mục) bảo mật quyền riêng tư và trình **Sao lưu & Khôi phục (`.json`)** trọn vẹn cài đặt + dữ liệu học từ cá nhân.
- **Tự kiểm tra bản mới mỗi 24 giờ** (`v1.4.6`): chỉ khi bàn phím đang mở, báo một lần trên thanh trạng thái.
- **Đèn nền và sóng tự nghỉ** (`v1.4.6`): đèn đứng yên sau 60 giây không gõ, sóng Liquid sau 15 giây, chạm là chạy lại.
- **Nền sóng cho Liquid ngoài MagicOS** (`v1.4.5`): máy không có kính hệ thống có nền sóng trôi dưới phím, mỗi phím bẻ cong sóng ở mép như thấu kính (Android 13 trở lên); tắt được trong trang Liquid.
- **Giao diện cài đặt hoàn toàn mới** (`v1.4.4`): thẻ, thanh tab và nút là kính lỏng trong suốt, bẻ cong dải lụa gấp nếp phía sau; một màu nhấn cam, chữ theo phông của máy.
- **0% chạy ngầm khi đóng bàn phím**: Vô hiệu hoá triệt để mọi dịch vụ huấn luyện ngầm (`:train`), thu thập số liệu (`:primes_lifeboat`, `Phenotype`, `DailyPing`) và tác vụ `JobScheduler` / `WorkManager` định kỳ. Ngay khi ẩn bàn phím (`onWindowHidden`), mọi cảm biến màu, bộ đếm khung hình `Choreographer` và luồng âm thanh chờ về mức **0% CPU / 0 FPS**, giữ nguyên phản hồi mở bàn phím tức thì `0ms`.

---

## Yêu cầu hệ thống & Cài đặt

- **Hệ điều hành**: Android 10 trở lên (`API 29–36`, tương thích đầy đủ Android 14 / 15 / 16 và chuẩn trang bộ nhớ **16KB**).
- **Kiến trúc CPU**: `arm64-v8a` (64-bit).
- **Hướng dẫn cài đặt**:
  1. Tải gói `GBrams-1.4.8-vi.apk` (hoặc bản mới nhất) tại mục [GitHub Releases](https://github.com/hungnq131193-ux/GBrams/releases/latest).
  2. Cài đặt APK, mở ứng dụng **GBrams**, cấp quyền trong **Cài đặt hệ thống → Bàn phím trên màn hình** và chọn **GBrams** làm bàn phím mặc định.
  3. Các bản phát hành tiếp theo có thể kiểm tra, xác thực **SHA-256** và cập nhật OTA trực tiếp ngay trong mục **Bàn phím → Kiểm tra cập nhật** (tự động bảo toàn 100% từ điển thói quen cá nhân).

---

## ☕ Ủng hộ tác giả — Trạm Tiếp Caffeine

**GBrams** hoàn toàn miễn phí, **0 quảng cáo**, **0 theo dõi dữ liệu** và tự ngủ đông **0% pin** khi đóng bàn phím — chỉ có tác giả là thức đêm gõ code, dẹp bug và tối ưu từng khung hình 120Hz bằng cà phê đen.

Nếu bàn phím giúp bạn nhắn tin mượt hơn, tán crush dính hơn hay chat công việc đỡ sai chính tả hơn, bạn có thể mời tác giả một ly cà phê tiếp sức ngay trong mục **Ủng hộ tác giả (☕)** của ứng dụng hoặc quét mã **VietQR** bên dưới:

<p align="center">
  <img src="docs/donate-mbbank-qr.png" width="340" alt="MBBank VietQR - NGUYEN QUOC HUNG - 89988889993">
</p>

<div align="center">

| Ngân hàng | Số tài khoản | Chủ tài khoản | Thực đơn tiếp sức gợi ý |
| :--- | :--- | :--- | :--- |
| **MBBank** *(Ngân hàng Quân đội)* | **`89988889993`** | **NGUYEN QUOC HUNG** | ☕ Cà phê đen · 🧋 Trà sữa · 🍜 Phở tái lăn |

</div>

> **Cam kết 3 không**: **Không quảng cáo** · **Không khoá tính năng đòi phí** · **Không buồn nếu bạn chỉ ghé ngắm mã QR cho vui rồi đi ra**. Mọi sự ủng hộ đều hoàn toàn tự nguyện để tiếp thêm năng lượng duy trì dự án; toàn bộ tính năng của GBrams luôn mở 100% cho tất cả mọi người!

---

## Cấu trúc mã nguồn & Kiểm định tự động (9 Gates)

| Thành phần | Vai trò |
| :--- | :--- |
| `src/com/bramsgboard/mod/` | Trung tâm giao diện cài đặt, điều phối 4 nhân hiển thị, nhân gõ thông minh & học thói quen, bảng nhớ tạm, tìm kiếm, sao lưu JSON, cập nhật OTA và quản lý năng lượng |
| `src_root/` & `src_liquid/` | Cầu nối trực tiếp `LatinIme` (`BramsLatinBridge`, `GBramsDefaultBridge`) và cầu nối kết xuất kính lỏng (`LiquidBridge`) |
| `patch_clean_axml.py` | Trình vá nhị phân `AndroidManifest.xml` & tài nguyên AXML xác định (tắt 12 dịch vụ chạy ngầm, cấu hình `FileProvider` OTA & bố cục Telex) |
| `build_clean_apk.py` | Quy trình biên dịch tự động, chạy kiểm thử đơn vị JVM (`TestCleanBrams.java`), căn lề 16KB (`zipalign -P 16 4`) và ký số APK `v2 + v3` |
| `verify_clean_apk.py` | Bộ 9 cổng kiểm định tự động: căn lề 16KB, chữ ký `v2+v3`, `aapt2 badging`, cây XML nhị phân, biểu tượng, tài nguyên `.so`/`.wav`, liên kết chéo `D8` 33.100+ lớp, dịch ngược `JADX` & quy tắc `ART ClassLinker` |

```bash
# 1. Biên dịch mã cầu nối, chạy toàn bộ kiểm thử đơn vị JVM và đóng gói APK
python3 -B build_clean_apk.py

# 2. Chạy đủ 9 cổng kiểm định tự động trên gói APK đã ký
python3 -B verify_clean_apk.py
```

### Quy trình phát hành CI/CD
1. Cập nhật số phiên bản trong tệp [`VERSION`](VERSION) và bổ sung ghi chú thay đổi ở đầu [`CHANGELOG.md`](CHANGELOG.md).
2. Đẩy lên nhánh `main` (hoặc tạo thẻ `vX.Y.Z`): GitHub Actions (`.github/workflows/android.yml`) tự động biên dịch, chạy bộ kiểm thử đơn vị + 9 cổng kiểm định APK, ký số và phát hành lên **GitHub Releases**.

---

## Giấy phép & Tuyên bố pháp lý (License & Legal Disclaimer)

### Giấy phép mã nguồn gốc ([MIT License](LICENSE) & [NOTICE](NOTICE))
- Toàn bộ **mã nguồn tích hợp gốc, giao diện cài đặt, kịch bản vá nhị phân AXML, công cụ đóng gói và bộ kiểm thử tự động** do tác giả kho lưu trữ tự biên soạn (`src/com/bramsgboard/mod/`, `src_root/`, `TestCleanBrams.java`, `build_*.py`, `patch_clean_axml.py`, `verify_clean_apk.py`, `docs/`) được cấp phép theo **[Giấy phép MIT (MIT License)](LICENSE)** phục vụ mục đích học tập và nghiên cứu phi thương mại.
- Các thành phần nhị phân đóng gói sẵn, mã máy thượng nguồn và nhãn hiệu của bên thứ ba **không** thuộc phạm vi cấp phép lại của giấy phép MIT và thuộc quyền sở hữu độc quyền của từng chủ sở hữu tương ứng (xem chi tiết phạm vi trong tệp **[`NOTICE`](NOTICE)**).

> **Vui lòng đọc kỹ tuyên bố miễn trừ trách nhiệm dưới đây trước khi tải xuống, biên dịch hoặc sử dụng dự án.**

### 1. Không liên kết & Quyền sở hữu nhãn hiệu (Non-Affiliation & Trademarks)
- **GBrams** là dự án nghiên cứu cá nhân độc lập, **KHÔNG** trực thuộc, **KHÔNG** được tài trợ, phê duyệt, uỷ quyền hay liên kết dưới bất kỳ hình thức nào với **Google LLC**, **Brams** (nhà phát triển Brams Keyboard), **Apple Inc.**, **Samsung Electronics Co., Ltd.**, **Honor Device Co., Ltd.** hoặc bất kỳ công ty con/đối tác nào của các tổ chức nêu trên.
- Tên gọi **Gboard**, **Android**, **Brams**, **Apple**, **Samsung**, **Honor**, **MagicOS** cùng các nhãn hiệu, biểu trưng và tài sản trí tuệ liên quan thuộc quyền sở hữu hợp pháp của từng chủ sở hữu tương ứng. Mọi sự đề cập trong tài liệu này chỉ mang tính chất mô tả kỹ thuật định danh (nominative fair use) nhằm giải thích khả năng tương thích của bản nghiên cứu.

### 2. Mục đích học thuật, nghiên cứu tương thích & sử dụng cá nhân phi thương mại
- Toàn bộ mã nguồn cầu nối và công cụ trong kho lưu trữ này được chia sẻ **cho mục đích nghiên cứu kỹ thuật, học tập kiến trúc hệ thống nhập liệu Android (interoperability research) và sử dụng cá nhân phi thương mại**.
- Dự án **hoàn toàn miễn phí**, **không chứa quảng cáo**, **không bán bản quyền hay khoá tính năng trả phí (no paywalls / no commercial licensing)** và **không thu thập, lưu trữ hay truyền tải dữ liệu gõ phím cá nhân** của người dùng về bất kỳ máy chủ bên thứ ba nào. Mục mời cà phê chỉ là hình thức cảm ơn tự nguyện dành cho thời gian nghiên cứu cá nhân của người duy trì kho lưu trữ, không gắn với bất kỳ giao dịch mua bán phần mềm hay quyền lợi thương mại nào.
- Người dùng yêu thích các tính năng gốc được khuyến khích tải xuống và ủng hộ trực tiếp các nhà phát triển chính thức của **Gboard** và **Brams Keyboard** trên cửa hàng ứng dụng chính thống (Google Play / App Store).

### 3. Cung cấp nguyên trạng & Tự chịu trách nhiệm (No Warranty & Limitation of Liability)
- Phần mềm và tài liệu được cung cấp **“NGUYÊN TRẠNG” ("AS IS")**, không kèm theo bất kỳ cam kết hay bảo đảm nào (dù rõ ràng hay ngụ ý) về tính ổn định, độ chính xác hoặc sự phù hợp cho một mục đích cụ thể.
- Tác giả kho lưu trữ không chịu trách nhiệm pháp lý đối với bất kỳ thiệt hại trực tiếp, gián tiếp, sự cố dữ liệu hoặc rủi ro phần mềm nào phát sinh từ việc cài đặt, sửa đổi hoặc sử dụng dự án này. Người dùng tự chịu hoàn toàn trách nhiệm tuân thủ pháp luật sở tại khi tải về và sử dụng trên thiết bị cá nhân của mình.

### 4. Quyền sở hữu trí tuệ & Liên hệ gỡ bỏ (Copyright / Takedown Notice)
- Dự án tôn trọng tuyệt đối quyền sở hữu trí tuệ của các tác giả và đơn vị phát triển phần mềm gốc.
- *English Notice*: **GBrams** is an independent, free, non-commercial, educational interoperability research project. Original integration code and build/verification scripts authored for this repository are licensed under the [MIT License](LICENSE), subject to the third-party exclusions in [NOTICE](NOTICE). GBrams is **not** affiliated with, endorsed by, or sponsored by Google LLC, Brams, Apple Inc., Samsung, Honor, or any third-party trademark owners. All third-party trademarks, binaries, and copyrights belong to their respective owners. Nothing in this repository is sold, paywalled, or intended to infringe upon any intellectual property rights or compete commercially with upstream products. If you are a copyright or trademark holder and believe that any content in this repository raises a legitimate legal or intellectual property concern, please open an Issue in this repository so the maintainer can review and promptly remove or address the material in good faith.
