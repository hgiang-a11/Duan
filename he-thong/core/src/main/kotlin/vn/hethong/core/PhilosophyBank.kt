package vn.hethong.core

/** Câu hỏi chọn đáp án. Lựa chọn đầu tiên trong nguồn luôn là đáp án đúng, app xáo trước khi hiện. */
internal class Choice(val ask: String, val right: String, vararg val wrong: String)

/**
 * Triết học Mác – Lênin, 4 mức đúng như mục 12.9:
 * nêu khái niệm → so sánh, giải thích → vận dụng vào đời sống → tổng hợp.
 */
internal object PhilosophyBank {
    val CONCEPTS = listOf(
        Choice(
            "Theo Lênin, vật chất là phạm trù triết học dùng để chỉ…",
            "thực tại khách quan được đem lại cho con người trong cảm giác",
            "mọi vật thể có khối lượng và hình dạng",
            "nguyên tử, phần nhỏ nhất không thể chia cắt",
            "tất cả những gì con người nghĩ ra",
        ),
        Choice(
            "Vấn đề cơ bản của triết học là vấn đề quan hệ giữa…",
            "tư duy và tồn tại (ý thức và vật chất)",
            "con người và máy móc",
            "cá nhân và gia đình",
            "khoa học và nghệ thuật",
        ),
        Choice("Phương thức tồn tại của vật chất là gì?", "Vận động", "Đứng im", "Không gian", "Ý thức"),
        Choice(
            "Không gian và thời gian là…",
            "hình thức tồn tại của vật chất",
            "sản phẩm của ý thức con người",
            "phương thức tồn tại của vật chất",
            "hai dạng vật chất đặc biệt, tồn tại riêng",
        ),
        Choice(
            "Nguồn gốc xã hội trực tiếp của ý thức là…",
            "lao động và ngôn ngữ", "bộ óc người", "giấc mơ và trực giác", "trò chơi và tín ngưỡng",
        ),
        Choice(
            "Bản chất của ý thức là…",
            "hình ảnh chủ quan của thế giới khách quan",
            "một dạng vật chất đặc biệt",
            "bản sao y nguyên của sự vật",
            "cái có trước và sinh ra vật chất",
        ),
        Choice(
            "Hai nguyên lý của phép biện chứng duy vật là…",
            "mối liên hệ phổ biến và sự phát triển",
            "vật chất và ý thức",
            "lượng và chất",
            "nguyên nhân và kết quả",
        ),
        Choice(
            "Quy luật nào chỉ ra nguồn gốc, động lực của sự phát triển?",
            "Thống nhất và đấu tranh của các mặt đối lập",
            "Từ thay đổi về lượng dẫn đến thay đổi về chất",
            "Phủ định của phủ định",
            "Quan hệ sản xuất phù hợp với lực lượng sản xuất",
        ),
        Choice(
            "Quy luật nào chỉ ra cách thức của sự phát triển?",
            "Từ thay đổi về lượng dẫn đến thay đổi về chất",
            "Thống nhất và đấu tranh của các mặt đối lập",
            "Phủ định của phủ định",
            "Quan hệ sản xuất phù hợp với lực lượng sản xuất",
        ),
        Choice(
            "Quy luật nào chỉ ra khuynh hướng của sự phát triển?",
            "Phủ định của phủ định",
            "Từ thay đổi về lượng dẫn đến thay đổi về chất",
            "Thống nhất và đấu tranh của các mặt đối lập",
            "Quan hệ sản xuất phù hợp với lực lượng sản xuất",
        ),
        Choice(
            "Chất của sự vật là…",
            "tính quy định khách quan vốn có, làm cho sự vật là nó chứ không phải cái khác",
            "số lượng, quy mô, tốc độ của sự vật",
            "nguyên liệu làm ra sự vật",
            "cảm nhận riêng của mỗi người về sự vật",
        ),
        Choice(
            "Trong quy luật lượng – chất, độ là…",
            "khoảng giới hạn mà lượng đổi chưa làm chất đổi căn bản",
            "thời điểm chất cũ mất đi",
            "sự chuyển hóa từ chất cũ sang chất mới",
            "đơn vị đo của lượng",
        ),
        Choice(
            "Trong quy luật lượng – chất, điểm nút là…",
            "thời điểm lượng đổi đủ để làm chất thay đổi",
            "khoảng mà chất chưa thay đổi",
            "nơi hai sự vật gặp nhau",
            "lúc sự vật ngừng vận động",
        ),
        Choice(
            "Thực tiễn là…",
            "toàn bộ hoạt động vật chất có mục đích, mang tính lịch sử – xã hội, nhằm cải tạo tự nhiên và xã hội",
            "toàn bộ suy nghĩ của con người về thế giới",
            "kinh nghiệm riêng của một người",
            "mọi hoạt động bản năng của con người",
        ),
        Choice(
            "Hình thức cơ bản nhất của thực tiễn là…",
            "hoạt động sản xuất vật chất",
            "hoạt động chính trị – xã hội",
            "thực nghiệm khoa học",
            "hoạt động nghệ thuật",
        ),
        Choice(
            "Tiêu chuẩn của chân lý là…",
            "thực tiễn", "ý kiến của số đông", "lời của người có uy tín", "sự rõ ràng trong suy nghĩ",
        ),
        Choice(
            "Các hình thức của nhận thức cảm tính, theo thứ tự, là…",
            "cảm giác → tri giác → biểu tượng",
            "khái niệm → phán đoán → suy lý",
            "tri giác → khái niệm → biểu tượng",
            "cảm giác → phán đoán → suy lý",
        ),
        Choice(
            "Các hình thức của nhận thức lý tính là…",
            "khái niệm, phán đoán, suy lý",
            "cảm giác, tri giác, biểu tượng",
            "khái niệm, cảm giác, biểu tượng",
            "tri giác, phán đoán, trực giác",
        ),
        Choice(
            "Lực lượng sản xuất gồm…",
            "người lao động và tư liệu sản xuất",
            "chỉ máy móc và nhà xưởng",
            "quan hệ sở hữu và phân phối",
            "nhà nước và pháp luật",
        ),
        Choice(
            "Quan hệ sản xuất gồm ba mặt…",
            "sở hữu tư liệu sản xuất, tổ chức quản lý, phân phối sản phẩm",
            "người lao động, công cụ, nguyên liệu",
            "cung, cầu, giá cả",
            "nhà nước, pháp luật, đạo đức",
        ),
        Choice(
            "Theo triết học Mác – Lênin, cơ sở hạ tầng của xã hội là…",
            "toàn bộ quan hệ sản xuất hợp thành cơ cấu kinh tế của xã hội",
            "đường sá, cầu cống, điện nước",
            "nhà nước, pháp luật, đạo đức",
            "toàn bộ máy móc của nền kinh tế",
        ),
        Choice(
            "Kiến trúc thượng tầng gồm…",
            "các tư tưởng xã hội cùng những thiết chế tương ứng như nhà nước, đảng phái",
            "các tòa nhà cao tầng và công trình công cộng",
            "toàn bộ quan hệ sản xuất của xã hội",
            "người lao động và công cụ lao động",
        ),
        Choice(
            "Hình thái kinh tế – xã hội gồm ba yếu tố cơ bản là…",
            "lực lượng sản xuất, quan hệ sản xuất, kiến trúc thượng tầng",
            "con người, đất đai, vốn",
            "nhà nước, thị trường, xã hội",
            "tự nhiên, dân số, công nghệ",
        ),
        Choice(
            "Theo Mác, trong tính hiện thực của nó, bản chất con người là…",
            "tổng hòa những quan hệ xã hội",
            "phần bản năng sinh học",
            "ý chí của mỗi cá nhân",
            "cái bất biến từ khi sinh ra",
        ),
        Choice(
            "Cái riêng là phạm trù chỉ…",
            "một sự vật, một hiện tượng, một quá trình nhất định",
            "những mặt lặp lại ở nhiều sự vật",
            "đặc điểm chỉ có ở một sự vật, không lặp lại",
            "quy luật chung của tự nhiên",
        ),
    )

    val COMPARE = listOf(
        Choice(
            "Chủ nghĩa duy vật khác chủ nghĩa duy tâm trước hết ở chỗ…",
            "cho rằng vật chất có trước và quyết định ý thức",
            "cho rằng ý thức không hề tồn tại",
            "chỉ quan tâm đến của cải vật chất",
            "không thừa nhận vai trò của khoa học",
        ),
        Choice(
            "Phương pháp biện chứng khác phương pháp siêu hình ở chỗ…",
            "xem xét sự vật trong mối liên hệ và vận động",
            "xem xét sự vật tách rời, đứng im",
            "chỉ dùng cho khoa học tự nhiên",
            "không cần quan sát thực tế",
        ),
        Choice(
            "Cái chung khác cái đơn nhất ở chỗ…",
            "cái chung lặp lại ở nhiều sự vật, cái đơn nhất chỉ có ở một sự vật",
            "cái chung tồn tại bên ngoài sự vật, cái đơn nhất ở bên trong",
            "cái chung do con người đặt ra, cái đơn nhất có thật",
            "cái chung không bao giờ thay đổi, cái đơn nhất luôn thay đổi",
        ),
        Choice(
            "Nguyên nhân khác nguyên cớ ở chỗ…",
            "nguyên nhân thật sự sinh ra kết quả, nguyên cớ chỉ là cái lý do bề ngoài",
            "nguyên nhân có sau kết quả, nguyên cớ có trước",
            "nguyên nhân luôn do con người tạo ra",
            "hai khái niệm này là một",
        ),
        Choice(
            "Vì sao nói vận động là tuyệt đối còn đứng im là tương đối?",
            "Vì đứng im chỉ xảy ra trong một quan hệ và một thời điểm nhất định",
            "Vì đứng im không hề tồn tại dưới bất kỳ dạng nào",
            "Vì con người không thể quan sát được sự đứng im",
            "Vì mọi vật đều chuyển động với cùng tốc độ",
        ),
        Choice(
            "Vì sao ý thức có thể tác động trở lại vật chất?",
            "Vì ý thức chỉ đạo hoạt động thực tiễn của con người, và hoạt động đó làm biến đổi vật chất",
            "Vì ý thức là một dạng năng lượng đẩy được vật thể",
            "Vì ý thức có trước vật chất",
            "Vì vật chất chỉ tồn tại khi có người nghĩ đến",
        ),
        Choice(
            "Nhận thức lý tính khác nhận thức cảm tính ở chỗ…",
            "phản ánh gián tiếp, khái quát, đi vào bản chất của sự vật",
            "phản ánh trực tiếp vẻ bề ngoài của sự vật",
            "không cần dựa vào nhận thức cảm tính",
            "luôn luôn đúng, không cần kiểm tra",
        ),
        Choice(
            "Phủ định biện chứng khác phủ định sạch trơn ở chỗ…",
            "có kế thừa những yếu tố tích cực của cái cũ",
            "xóa bỏ hoàn toàn cái cũ",
            "do lực lượng bên ngoài áp đặt",
            "đưa sự vật trở về đúng trạng thái ban đầu",
        ),
        Choice(
            "Vì sao sự phát triển được hình dung như đường xoáy ốc?",
            "Vì cái mới dường như lặp lại cái ban đầu nhưng trên cơ sở cao hơn",
            "Vì mọi sự vật đều quay về đúng điểm xuất phát",
            "Vì sự phát triển luôn đi xuống rồi mới đi lên",
            "Vì sự phát triển không có hướng nhất định",
        ),
        Choice(
            "Quan hệ giữa lực lượng sản xuất và quan hệ sản xuất là…",
            "lực lượng sản xuất quyết định, quan hệ sản xuất tác động trở lại",
            "quan hệ sản xuất quyết định, lực lượng sản xuất phụ thuộc hoàn toàn",
            "hai mặt tồn tại độc lập, không ảnh hưởng nhau",
            "chỉ có quan hệ khi có nhà nước",
        ),
        Choice(
            "Quan hệ giữa cơ sở hạ tầng và kiến trúc thượng tầng là…",
            "cơ sở hạ tầng quyết định, kiến trúc thượng tầng tác động trở lại",
            "kiến trúc thượng tầng quyết định, cơ sở hạ tầng chỉ đi theo",
            "hai mặt không liên quan đến nhau",
            "chỉ tác động lẫn nhau trong thời chiến",
        ),
        Choice(
            "Quan hệ giữa tồn tại xã hội và ý thức xã hội là…",
            "tồn tại xã hội quyết định, ý thức xã hội có tính độc lập tương đối",
            "ý thức xã hội quyết định tồn tại xã hội",
            "ý thức xã hội luôn thay đổi cùng lúc với tồn tại xã hội",
            "hai mặt giống hệt nhau",
        ),
        Choice(
            "Tất nhiên khác ngẫu nhiên ở chỗ…",
            "do nguyên nhân bên trong quyết định và trong điều kiện nhất định phải xảy ra như thế",
            "không có nguyên nhân nào cả",
            "chỉ xảy ra một lần duy nhất",
            "do hoàn cảnh bên ngoài tình cờ gây ra",
        ),
        Choice(
            "Khả năng khác hiện thực ở chỗ…",
            "khả năng là cái chưa có nhưng sẽ có khi đủ điều kiện",
            "khả năng là cái đang tồn tại thật",
            "khả năng không bao giờ xảy ra",
            "khả năng chỉ có trong trí tưởng tượng",
        ),
        Choice(
            "Quan hệ giữa nội dung và hình thức là…",
            "nội dung quyết định hình thức, hình thức tác động trở lại nội dung",
            "hình thức quyết định nội dung",
            "một nội dung chỉ có đúng một hình thức",
            "hình thức luôn đổi trước nội dung",
        ),
        Choice(
            "Câu nào đúng về bản chất và hiện tượng?",
            "Hiện tượng biểu hiện bản chất, nhưng có khi biểu hiện sai lệch",
            "Hiện tượng luôn trùng khớp hoàn toàn với bản chất",
            "Bản chất dễ thay đổi hơn hiện tượng",
            "Bản chất nhìn thấy ngay bằng mắt thường",
        ),
        Choice(
            "Vì sao thực tiễn là cơ sở của nhận thức?",
            "Vì thực tiễn đặt ra nhu cầu, cung cấp tài liệu và kiểm tra kết quả của nhận thức",
            "Vì thực tiễn thay thế được mọi lý luận",
            "Vì con người chỉ biết những gì tự mình làm",
            "Vì lý luận không có tác dụng gì",
        ),
        Choice(
            "Mâu thuẫn biện chứng là…",
            "hai mặt đối lập có thật trong sự vật, vừa thống nhất vừa đấu tranh với nhau",
            "hai câu nói trái ngược của cùng một người",
            "lỗi suy luận cần loại bỏ",
            "sự cãi nhau giữa hai người",
        ),
        Choice(
            "Chủ nghĩa duy vật biện chứng khác chủ nghĩa duy vật siêu hình ở chỗ…",
            "xem xét thế giới trong sự liên hệ, vận động và phát triển",
            "cho rằng ý thức có trước vật chất",
            "coi thế giới như một cỗ máy đứng yên",
            "phủ nhận vai trò của vật chất",
        ),
        Choice(
            "Vì sao nói chân lý có tính cụ thể?",
            "Vì mỗi chân lý gắn với điều kiện, hoàn cảnh nhất định",
            "Vì chân lý phải cầm nắm được",
            "Vì mỗi người có một chân lý riêng",
            "Vì chân lý không bao giờ phát triển thêm",
        ),
    )

    val APPLY = listOf(
        Choice(
            "\"Có công mài sắt, có ngày nên kim\" gần nhất với quy luật nào?",
            "Từ thay đổi về lượng dẫn đến thay đổi về chất",
            "Thống nhất và đấu tranh của các mặt đối lập",
            "Phủ định của phủ định",
            "Quan hệ sản xuất phù hợp với lực lượng sản xuất",
        ),
        Choice(
            "Ở áp suất thường, nước đun đến 100°C thì sôi. Mốc 100°C ở đây là…",
            "điểm nút", "độ", "chất", "mâu thuẫn",
        ),
        Choice(
            "Tích lũy đủ tín chỉ, sinh viên tốt nghiệp và trở thành cử nhân. Việc trở thành cử nhân là…",
            "bước nhảy", "độ", "lượng", "nguyên cớ",
        ),
        Choice(
            "Thuộc hết công thức nhưng không làm bài tập nên vào thi không giải được. Đó là tách rời…",
            "lý luận với thực tiễn",
            "nội dung với hình thức",
            "cái chung với cái riêng",
            "khả năng với hiện thực",
        ),
        Choice(
            "Xem lại bài thi trượt, giữ cách học đúng và bỏ cách học sai cho lần sau. Đó là…",
            "phủ định biện chứng", "phủ định sạch trơn", "đứng im tương đối", "nguyên cớ",
        ),
        Choice(
            "Kết luận về một người chỉ sau một lần gặp là trái với…",
            "quan điểm toàn diện", "quy luật lượng – chất", "quy luật giá trị", "nguyên tắc tập trung dân chủ",
        ),
        Choice(
            "Cho rằng ai học kém thì mãi mãi học kém là trái với…",
            "quan điểm phát triển", "quan điểm duy vật", "nguyên lý nguyên nhân – kết quả", "tính khách quan của vật chất",
        ),
        Choice(
            "Đặt kế hoạch bất chấp điều kiện thực tế, chỉ dựa vào mong muốn là bệnh…",
            "chủ quan duy ý chí", "giáo điều", "kinh nghiệm chủ nghĩa", "bảo thủ",
        ),
        Choice(
            "Bê nguyên cách học của người khác, không xét hoàn cảnh của mình là bệnh…",
            "giáo điều", "chủ quan duy ý chí", "kinh nghiệm chủ nghĩa", "nóng vội",
        ),
        Choice(
            "Chỉ tin kinh nghiệm cũ, coi thường sách vở là bệnh…",
            "kinh nghiệm chủ nghĩa", "giáo điều", "chủ quan duy ý chí", "nóng vội",
        ),
        Choice(
            "Hạt lúa nảy mầm thành cây lúa, cây lúa lại cho nhiều hạt mới. Quá trình này minh họa…",
            "phủ định của phủ định",
            "đứng im tương đối",
            "quan hệ giữa nội dung và hình thức",
            "nguyên nhân và nguyên cớ",
        ),
        Choice(
            "Nhu cầu làm nội dung số tăng mạnh nên ngành đa phương tiện ra đời. Điều đó cho thấy…",
            "thực tiễn là động lực của nhận thức và khoa học",
            "khoa học phát triển không cần thực tiễn",
            "ý thức có trước vật chất",
            "cái ngẫu nhiên quyết định mọi thứ",
        ),
        Choice(
            "Nhóm làm dự án tranh luận hai ý trái ngược rồi tìm ra phương án tốt hơn cả hai. Đó là…",
            "giải quyết mâu thuẫn để phát triển",
            "xóa bỏ mọi mâu thuẫn từ đầu",
            "phủ định sạch trơn",
            "đứng im tương đối",
        ),
        Choice(
            "Điểm thấp làm bạn chán học, chán học lại làm điểm thấp hơn. Điều này cho thấy…",
            "kết quả có thể tác động trở lại nguyên nhân",
            "kết quả không liên quan đến nguyên nhân",
            "nguyên nhân có sau kết quả",
            "mọi việc đều ngẫu nhiên",
        ),
        Choice(
            "Có năng khiếu vẽ nhưng không luyện tập nên chưa vẽ đẹp. Năng khiếu lúc này mới là…",
            "khả năng", "hiện thực", "kết quả", "hiện tượng",
        ),
        Choice(
            "Chữa bệnh phải tìm ra cái gây bệnh chứ không chỉ hạ sốt. Đây là vận dụng cặp phạm trù…",
            "nguyên nhân – kết quả", "khả năng – hiện thực", "cái chung – cái riêng", "nội dung – hình thức",
        ),
        Choice(
            "Điện thoại thay vỏ mới nhưng phần mềm vẫn cũ và chậm. Đó mới là thay đổi về…",
            "hình thức", "nội dung", "bản chất", "chất",
        ),
        Choice(
            "Tăng thời gian học từ 30 lên 45 rồi 60 phút thay vì nhảy ngay lên 4 giờ là vận dụng…",
            "tích lũy dần về lượng, tránh nôn nóng",
            "phủ định sạch trơn",
            "bỏ qua sự tích lũy",
            "quan hệ giữa nguyên nhân và nguyên cớ",
        ),
        Choice(
            "Kinh tế số phát triển, pháp luật phải sửa đổi theo. Điều này cho thấy…",
            "cơ sở hạ tầng quyết định kiến trúc thượng tầng",
            "kiến trúc thượng tầng quyết định cơ sở hạ tầng",
            "pháp luật không liên quan đến kinh tế",
            "ý thức sinh ra vật chất",
        ),
        Choice(
            "Mỗi chiếc lá đều là lá, nhưng không có hai chiếc lá giống hệt nhau. Câu này nói về…",
            "cái chung và cái đơn nhất cùng có trong mỗi cái riêng",
            "nguyên nhân và kết quả",
            "khả năng và hiện thực",
            "tất nhiên và ngẫu nhiên",
        ),
    )

    val SYNTHESIS = listOf(
        Choice(
            "Từ nguyên lý về mối liên hệ phổ biến, ta rút ra…",
            "quan điểm toàn diện và quan điểm lịch sử – cụ thể",
            "chỉ cần xem xét mặt quan trọng nhất",
            "quan điểm chờ đợi sự vật tự thay đổi",
            "mọi mối liên hệ có vai trò ngang nhau",
        ),
        Choice(
            "Từ quan hệ giữa vật chất và ý thức, ta rút ra yêu cầu…",
            "tôn trọng khách quan, đồng thời phát huy tính năng động chủ quan",
            "chỉ làm theo ý chí của mình",
            "chỉ chờ điều kiện khách quan chín muồi",
            "coi ý thức quyết định tất cả",
        ),
        Choice(
            "Theo Lênin, con đường biện chứng của nhận thức chân lý là…",
            "từ trực quan sinh động đến tư duy trừu tượng, rồi từ tư duy trừu tượng đến thực tiễn",
            "từ tư duy trừu tượng đến trực quan sinh động",
            "từ thực tiễn đến niềm tin",
            "chỉ cần tư duy trừu tượng",
        ),
        Choice(
            "Theo chủ nghĩa duy vật lịch sử, người sáng tạo chân chính ra lịch sử là…",
            "quần chúng nhân dân", "các vĩ nhân", "các nhà khoa học", "nhà nước",
        ),
        Choice(
            "Cơ sở của sự tồn tại và phát triển của xã hội loài người là…",
            "sản xuất vật chất", "ý chí của người lãnh đạo", "hoạt động nghệ thuật", "sự gia tăng dân số",
        ),
        Choice(
            "Trong lực lượng sản xuất, yếu tố động nhất, cách mạng nhất là…",
            "công cụ lao động", "đất đai", "nguyên liệu", "kho bãi",
        ),
        Choice(
            "Nói sự phát triển của các hình thái kinh tế – xã hội là quá trình lịch sử – tự nhiên nghĩa là…",
            "nó tuân theo quy luật khách quan, không theo ý muốn chủ quan của con người",
            "nó giống hệt sự tiến hóa của động vật",
            "con người không có vai trò gì trong lịch sử",
            "nước nào cũng phải đi qua đúng thứ tự như nhau",
        ),
        Choice(
            "Xét về bản chất, nhà nước là…",
            "công cụ quyền lực của giai cấp thống trị về kinh tế",
            "tổ chức đứng ngoài mọi giai cấp",
            "tổ chức có từ khi có loài người",
            "sự thỏa thuận tự nguyện của mọi người",
        ),
        Choice(
            "Ba tính chất của mối liên hệ là…",
            "khách quan, phổ biến, đa dạng phong phú",
            "chủ quan, tạm thời, đơn nhất",
            "khách quan, ngẫu nhiên, bất biến",
            "tuyệt đối, đứng im, riêng lẻ",
        ),
        Choice(
            "Câu nào đúng về cái chung và cái riêng?",
            "Cái chung chỉ tồn tại trong cái riêng, thông qua cái riêng",
            "Cái chung tồn tại trước và bên ngoài cái riêng",
            "Cái riêng tồn tại mà không liên hệ gì với cái chung",
            "Cái riêng nghèo nàn hơn cái chung",
        ),
        Choice(
            "Mâu thuẫn quy định bản chất của sự vật và tồn tại suốt quá trình phát triển của nó là…",
            "mâu thuẫn cơ bản", "mâu thuẫn chủ yếu", "mâu thuẫn thứ yếu", "mâu thuẫn bên ngoài",
        ),
        Choice(
            "Ý thức xã hội thường thay đổi chậm hơn tồn tại xã hội, một lý do là…",
            "thói quen, truyền thống có sức ỳ lớn",
            "con người không thể nhận thức được xã hội",
            "tồn tại xã hội không bao giờ thay đổi",
            "ý thức xã hội không chịu ảnh hưởng của đời sống",
        ),
        Choice(
            "Ba hình thức của chủ nghĩa duy vật trong lịch sử là…",
            "chất phác, siêu hình, biện chứng",
            "chủ quan, khách quan, tuyệt đối",
            "cổ đại, trung đại, cận đại",
            "tự nhiên, xã hội, tư duy",
        ),
        Choice(
            "Hai hình thức của chủ nghĩa duy tâm là…",
            "duy tâm chủ quan và duy tâm khách quan",
            "duy tâm cổ đại và duy tâm hiện đại",
            "duy tâm biện chứng và duy tâm kinh tế",
            "duy tâm tự nhiên và duy tâm xã hội",
        ),
        Choice(
            "Giữ quan hệ sản xuất cũ khi lực lượng sản xuất đã phát triển mạnh thì…",
            "quan hệ sản xuất sẽ kìm hãm lực lượng sản xuất",
            "lực lượng sản xuất phát triển nhanh hơn",
            "không có ảnh hưởng gì",
            "kiến trúc thượng tầng sẽ biến mất",
        ),
        Choice(
            "Hai mặt của vấn đề cơ bản của triết học là…",
            "vật chất hay ý thức có trước; con người có nhận thức được thế giới không",
            "thế giới có bao nhiêu chất; thế giới do ai tạo ra",
            "cái gì đẹp; cái gì tốt",
            "xã hội có mấy giai cấp; nhà nước ra đời khi nào",
        ),
    )

    fun ofGate(gate: Int): List<Choice> = when (gate) {
        1 -> CONCEPTS
        2 -> COMPARE
        3 -> APPLY
        else -> SYNTHESIS
    }
}
