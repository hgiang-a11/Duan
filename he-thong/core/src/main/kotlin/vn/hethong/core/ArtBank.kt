package vn.hethong.core

/** Câu hỏi nhanh về Vẽ và Đồ họa, và đề cho thử thách Vẽ nhanh. */
internal object ArtBank {
    val DRAWING = listOf(
        Choice(
            "Trong phối cảnh 1 điểm, các cạnh đi theo chiều sâu sẽ…",
            "cùng hội tụ về một điểm trên đường chân trời",
            "song song với nhau trên giấy",
            "hội tụ về hai điểm khác nhau",
            "vuông góc với đường chân trời",
        ),
        Choice("Đường chân trời trong phối cảnh ứng với…", "tầm mắt người nhìn", "mép dưới tờ giấy", "đỉnh của vật cao nhất", "vị trí nguồn sáng"),
        Choice(
            "Phối cảnh 2 điểm hợp nhất khi…",
            "nhìn vật từ phía góc cạnh của nó",
            "nhìn thẳng vào mặt trước của vật",
            "nhìn vật từ ngay trên đỉnh xuống",
            "vẽ vật không có cạnh",
        ),
        Choice("Trong phối cảnh, vật càng xa thì…", "càng nhỏ và càng ít chi tiết", "càng to và rõ", "càng đậm màu", "giữ nguyên kích thước"),
        Choice(
            "Trên khối cầu có ánh sáng từ một phía, chỗ tối nhất thường nằm ở…",
            "giữa mảng sáng và phần phản quang", "ngay sát mép ngoài cùng", "điểm gần nguồn sáng nhất", "chính giữa hình tròn",
        ),
        Choice(
            "Phản quang là…",
            "ánh sáng hắt từ xung quanh vào phần tối của vật",
            "điểm sáng nhất trên vật",
            "bóng của vật in trên mặt bàn",
            "phần vật bị che khuất",
        ),
        Choice("Bóng đổ của vật nằm về phía…", "ngược với nguồn sáng", "cùng phía với nguồn sáng", "luôn ở bên trái", "luôn ở phía trước vật"),
        Choice(
            "Quy tắc một phần ba dùng để…",
            "đặt vật chính lệch khỏi tâm cho bố cục sinh động",
            "chia đều ánh sáng cho ba vật",
            "giới hạn ba màu trong một bức tranh",
            "vẽ đúng ba vật thể",
        ),
        Choice("Thay đổi độ đậm nhạt của nét giúp…", "diễn tả khối, khoảng cách và điểm nhấn", "vẽ nhanh hơn", "tiết kiệm giấy", "giấu chỗ vẽ sai"),
        Choice("Nhóm màu nóng gồm…", "đỏ, cam, vàng", "xanh dương, xanh lục, tím", "đen, trắng, xám", "xanh lục, xám, tím"),
        Choice("Hai màu bổ túc là hai màu…", "nằm đối diện nhau trên vòng màu", "nằm cạnh nhau trên vòng màu", "cùng độ sáng", "cùng là màu nóng"),
        Choice(
            "Khi vẽ theo mẫu, cách kiểm tra tỉ lệ thường dùng là…",
            "giơ bút ngang tầm mắt để đo và so sánh", "vẽ chi tiết nhỏ trước", "đoán bằng cảm giác", "tô đậm toàn bộ hình",
        ),
        Choice("Trước khi vẽ chi tiết nên…", "dựng khung hình và các mảng lớn", "tô bóng thật đậm", "vẽ xong từng góc nhỏ", "viết chữ ký"),
        Choice(
            "Khoảng trống quanh vật chính có tác dụng…",
            "làm nổi vật chính và giúp bố cục thoáng", "làm bức tranh thiếu nội dung", "chỉ để ghi chú", "khiến vật chính nhỏ đi",
        ),
    )

    val GRAPHICS = listOf(
        Choice(
            "Ảnh điểm (ghép từ các ô màu) khác hình véc-tơ (vẽ bằng công thức) ở chỗ…",
            "phóng to ảnh điểm sẽ vỡ, phóng to hình véc-tơ vẫn nét",
            "ảnh điểm không có màu",
            "hình véc-tơ chỉ có một màu",
            "hình véc-tơ luôn nặng hơn",
        ),
        Choice("Hệ màu dùng cho màn hình là…", "RGB (đỏ, lục, lam)", "CMYK (bốn màu mực in)", "chỉ đen trắng", "Pantone"),
        Choice("Hệ màu dùng khi in ấn là…", "CMYK (bốn màu mực in)", "RGB (đỏ, lục, lam)", "HSL", "sRGB"),
        Choice("Tương phản trong thiết kế chủ yếu để…", "tạo điểm nhấn và giúp dễ đọc", "làm đầy trang", "giảm số trang", "che lỗi chính tả"),
        Choice("Các phần có liên quan với nhau nên đặt…", "gần nhau", "ở bốn góc trang", "cách đều toàn trang", "ở hai trang khác nhau"),
        Choice("Canh lề thẳng hàng giúp…", "bố cục gọn, các phần gắn với nhau", "chữ to hơn", "tiết kiệm mực", "tăng số màu"),
        Choice("Một ấn phẩm thường nên dùng khoảng…", "1–3 kiểu chữ", "5–7 kiểu chữ", "mỗi dòng một kiểu chữ", "ít nhất 10 kiểu chữ"),
        Choice("Khoảng cách giữa các dòng quá hẹp sẽ làm chữ…", "khó đọc", "sang trọng hơn", "to hơn", "đổi màu"),
        Choice("Chữ có chân (serif) là kiểu chữ…", "có gạch nhỏ ở đầu các nét", "luôn viết hoa", "luôn nghiêng", "không có nét đậm"),
        Choice("Logo cần in khổ lớn nên lưu dạng…", "véc-tơ (SVG, PDF)", "JPG cỡ nhỏ", "ảnh chụp màn hình", "GIF"),
        Choice("Độ phân giải thường dùng để in đẹp là…", "300 điểm mỗi inch", "72 điểm mỗi inch", "30 điểm mỗi inch", "10 điểm mỗi inch"),
        Choice("Khung lưới trong thiết kế dùng để…", "canh các phần thẳng hàng và nhất quán", "trang trí nền", "đánh số trang", "chọn màu"),
    )

    /** Đề Vẽ nhanh theo ải: khối 1 điểm tụ → 2 điểm tụ → bố cục sáng tối → bố cục có chất liệu. */
    val TASKS: List<List<String>> = listOf(
        listOf(
            "Khối hộp nhìn thẳng mặt trước", "Dãy 3 khối hộp nằm trên cùng một mặt bàn", "Căn phòng trống nhìn thẳng vào tường",
            "Hành lang có 2 cửa hai bên", "Con đường thẳng có hàng cây", "Bậc thang 4 bậc nhìn từ trước",
            "Kệ sách 3 ngăn nhìn thẳng", "Khối trụ nằm dọc theo chiều sâu",
        ),
        listOf(
            "Khối hộp nhìn từ góc cạnh", "Hai khối hộp chồng lên nhau", "Ngôi nhà mái dốc nhìn từ góc", "Chiếc bàn 4 chân nhìn từ góc",
            "Góc phố có 2 tòa nhà", "Quyển sách dày đặt nghiêng trên bàn", "Chiếc hộp mở nắp", "Chiếc ghế nhìn từ góc",
        ),
        listOf(
            "Quả táo và cái cốc, ánh sáng từ bên trái", "Khối cầu và khối hộp, có bóng đổ", "Chai nước cạnh quyển sách, sáng từ trên",
            "Bát cơm và đôi đũa, 3 mức đậm nhạt", "Đèn bàn đang sáng trong góc tối", "Balo dựa vào tường, có bóng đổ",
            "Ba khối cơ bản xếp thành nhóm", "Bàn tay cầm bút, 3 mức đậm nhạt",
        ),
        listOf(
            "Góc bàn học có đèn, 4 mức đậm nhạt", "Cửa sổ buổi chiều với vệt nắng trên sàn", "Ly thủy tinh có nước và phản sáng",
            "Vật bằng kim loại bóng, có phản quang rõ", "Khăn vải vắt trên ghế, diễn tả nếp gấp", "Con hẻm nhỏ buổi tối có một ngọn đèn",
            "Giỏ trái cây có ít nhất 4 vật", "Bậc thềm trước nhà có cây và bóng lá",
        ),
    )

    val CRITERIA: List<List<String>> = listOf(
        listOf("Có đường chân trời và 1 điểm tụ", "Các cạnh chiều sâu đi về đúng điểm tụ", "Cạnh đứng thẳng đứng, cạnh ngang nằm ngang"),
        listOf("Có đường chân trời và 2 điểm tụ", "Mỗi nhóm cạnh đi về đúng điểm tụ của nó", "Mọi cạnh đứng đều thẳng đứng"),
        listOf("Xác định rõ hướng ánh sáng", "Có ít nhất 3 mức đậm nhạt", "Có bóng đổ đúng hướng"),
        listOf("Bố cục có vật chính rõ ràng", "Có ít nhất 4 mức đậm nhạt", "Diễn tả được chất liệu của vật chính", "Có bóng đổ và phản quang"),
    )
}
