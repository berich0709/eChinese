"""补充印尼语详解与带拼音例句（给 24 句语法点、100+ 重点/高频词、总结页加印尼语说明与生活例句）。

直接更新 ../data.js 并调用 app.py 生成 App 里的 VideoDemoJson.kt；不需要重新跑分词。
用法：cd design/video-demo/build && python3 enrich.py
"""
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
DATA_JS = ROOT / "data.js"


def ex(zh: str, py: str, idn: str) -> dict:
    return {"zh": zh, "py": py, "id": idn}


# 24 句的语法 / 句型讲解（每句都有印尼语详解 + 中文要点 + 2 条带拼音和印尼语翻译的生活例句）
SENTENCE_GRAMMAR = {
    0: {
        "pattern": "受……的影响",
        "gloss": "terdampak oleh … / dipengaruhi oleh …",
        "zh": "表示原因或外部因素造成的结果，书面和新闻里非常常用：受 + 原因 + 的影响。",
        "id": "Menyatakan sebab atau dampak dari faktor luar (sering dipakai di berita & tulisan formal). Polanya: 受 + penyebab + 的影响.",
        "examples": [
            ex("受天气的影响，航班推迟了两个小时。", "Shòu tiānqì de yǐngxiǎng, hángbān tuīchí le liǎng ge xiǎoshí.", "Karena terdampak cuaca, penerbangan ditunda dua jam."),
            ex("受大雨的影响，今天路上很堵车。", "Shòu dàyǔ de yǐngxiǎng, jīntiān lùshang hěn dǔchē.", "Akibat hujan deras, jalanan hari ini sangat macet."),
        ],
    },
    1: {
        "pattern": "开始 + 动词",
        "gloss": "mulai melakukan …",
        "zh": "「开始」后面直接跟动词短语，表示一个动作或状态启动；时间词（3月13日）通常放在句首或主语后。",
        "id": "开始 diikuti langsung oleh kata kerja untuk menyatakan suatu kegiatan dimulai. Keterangan waktu (3月13日) diletakkan di awal kalimat atau sebelum kata kerja.",
        "examples": [
            ex("下个月，这家餐厅开始营业。", "Xià ge yuè, zhè jiā cāntīng kāishǐ yíngyè.", "Bulan depan, restoran ini mulai beroperasi."),
            ex("我从今年开始学习中文。", "Wǒ cóng jīnnián kāishǐ xuéxí Zhōngwén.", "Saya mulai belajar bahasa Mandarin sejak tahun ini."),
        ],
    },
    2: {
        "pattern": "对于……来说",
        "gloss": "bagi … / menurut …",
        "zh": "用来引出评价的角度或对象，后面常接评价或感受：对于 + 人/事 + 来说，……。",
        "id": "Digunakan untuk menyatakan sudut pandang seseorang sebelum memberi penilaian atau perasaan. Polanya: 对于 + orang/hal + 来说，…… (dalam bahasa lisan sering disingkat 对……来说).",
        "examples": [
            ex("对于印尼学生来说，声调最难。", "Duìyú Yìnní xuésheng lái shuō, shēngdiào zuì nán.", "Bagi pelajar Indonesia, nada adalah yang paling sulit."),
            ex("对于我来说，和家人一起吃饭最开心。", "Duìyú wǒ lái shuō, hé jiārén yìqǐ chīfàn zuì kāixīn.", "Bagi saya, makan bersama keluarga adalah hal paling menyenangkan."),
        ],
    },
    3: {
        "pattern": "第 + 数字 + 量词 / 地址从大到小",
        "gloss": "yang ke-… (urutan) & urutan alamat dari besar ke kecil",
        "zh": "「第 + 数字」表顺序（第一天、第二次）。中文地址和时间都从大到小（市→区→路），与印尼语正好相反。",
        "id": "第 + angka menyatakan urutan (第一天 = hari pertama). Urutan alamat bahasa Mandarin selalu dari besar ke kecil (Kota → Distrik → Jalan), kebalikan dari bahasa Indonesia.",
        "examples": [
            ex("今天是我来中国的第三天。", "Jīntiān shì wǒ lái Zhōngguó de dì-sān tiān.", "Hari ini adalah hari ketiga saya berada di Tiongkok."),
            ex("他住在北京市朝阳区建国路。", "Tā zhù zài Běijīng Shì Cháoyáng Qū Jiànguó Lù.", "Dia tinggal di Jalan Jianguo, Distrik Chaoyang, Kota Beijing."),
        ],
    },
    4: {
        "pattern": "数字 + 多（点多 / 多天）",
        "gloss": "lebih sedikit dari angka tersebut (… lewat / …-an)",
        "zh": "「多」放在量词或单位后面表示比该数字多一点（4点多、40多天、一个多月），中文里非常高频。",
        "id": "多 setelah angka/satuan berarti sedikit lebih dari angka itu: 4点多 (pukul 4 lewat), 40多天 (40-an hari), 一个多月 (lebih dari sebulan).",
        "examples": [
            ex("我们下午五点多在门口见面吧。", "Wǒmen xiàwǔ wǔ diǎn duō zài ménkǒu jiànmiàn ba.", "Kita ketemu di depan pintu sore ini sekitar pukul 5 lewat ya."),
            ex("他已经在这里等了二十多分钟。", "Tā yǐjīng zài zhèlǐ děng le èrshí duō fēnzhōng.", "Dia sudah menunggu di sini lebih dari 20 menit."),
        ],
    },
    5: {
        "pattern": "首先……然后……最后……",
        "gloss": "pertama-tama … lalu … terakhir …",
        "zh": "介绍流程、步骤时的标准三段连接词（第 6、7 句连用），让表达很有条理。",
        "id": "Tiga kata sambung standar untuk menjelaskan urutan langkah atau prosedur (dipakai bersambung di kalimat ini dan kalimat berikutnya) agar penjelasan rapi dan jelas.",
        "examples": [
            ex("首先洗手，然后点菜，最后结账。", "Shǒuxiān xǐshǒu, ránhòu diǎncài, zuìhòu jiézhàng.", "Pertama cuci tangan, lalu pesan makanan, terakhir bayar."),
            ex("学中文首先要练声调，然后记常用词，最后多开口说。", "Xué Zhōngwén shǒuxiān yào liàn shēngdiào, ránhòu jì chángyòngcí, zuìhòu duō kāikǒu shuō.", "Belajar Mandarin pertama harus latihan nada, lalu hafalkan kosakata umum, terakhir banyak bicara."),
        ],
    },
    6: {
        "pattern": "由 + 执行者 + 动词",
        "gloss": "dilakukan oleh … (formal / pasif halus)",
        "zh": "书面语中引出动作的执行者，相当于印尼语的 di- … oleh …：由工作人员引导 = dipandu oleh petugas。",
        "id": "Gaya formal untuk menunjukkan pelaku tindakan, sepadan dengan bentuk pasif 'di-… oleh …' dalam bahasa Indonesia: 由工作人员引导 = dipandu oleh petugas.",
        "examples": [
            ex("这件事由王老师负责。", "Zhè jiàn shì yóu Wáng lǎoshī fùzé.", "Urusan ini ditanggungjawabi oleh Guru Wang."),
            ex("今天的晚饭由我来请客。", "Jīntiān de wǎnfàn yóu wǒ lái qǐngkè.", "Makan malam hari ini saya yang traktir."),
        ],
    },
    7: {
        "pattern": "修饰语 + 的 + 名词",
        "gloss": "keterangan di depan kata benda (kebalikan urutan Indonesia)",
        "zh": "中文里所有修饰名词的短语都放在名词前面、用「的」连接；印尼语用 yang 放在后面。",
        "id": "Dalam bahasa Mandarin, semua keterangan diletakkan SEBELUM kata benda dengan penghubung 的. Bahasa Indonesia kebalikannya (kata benda + yang + keterangan).",
        "examples": [
            ex("排队买奶茶的人非常多。", "Páiduì mǎi nǎichá de rén fēicháng duō.", "Orang yang antre membeli teh susu sangat banyak."),
            ex("我昨天买的那本书很有意思。", "Wǒ zuótiān mǎi de nà běn shū hěn yǒu yìsi.", "Buku yang saya beli kemarin sangat menarik."),
        ],
    },
    8: {
        "pattern": "位（敬称量词）& 还在 + 动词",
        "gloss": "kata penggolong sopan untuk orang & masih sedang …",
        "zh": "「位」比「个」更礼貌（20多位客人、这位先生）；「还在 + 动词」表示动作到现在仍在进行。",
        "id": "位 adalah kata penggolong orang yang lebih sopan daripada 个 (dipakai untuk tamu, guru, pelanggan). 还在 + kata kerja berarti 'masih sedang melakukan sesuatu'.",
        "examples": [
            ex("请问您几位？里面请。", "Qǐngwèn nín jǐ wèi? Lǐmiàn qǐng.", "Permisi, untuk berapa orang? Silakan masuk."),
            ex("已经晚上十点了，他还在办公室加班。", "Yǐjīng wǎnshang shí diǎn le, tā hái zài bàngōngshì jiābān.", "Sudah pukul 10 malam, dia masih lembur di kantor."),
        ],
    },
    9: {
        "pattern": "必须 + 动词 + 在 + 范围以下/以内",
        "gloss": "harus dibatasi di bawah / dalam batas …",
        "zh": "「必须」表硬性规定；「动词 + 在 + 数量以下」表限制上限；百分比读作「百分之 + 数字」（50% = 百分之五十）。",
        "id": "必须 menyatakan kewajiban mutlak. Kata kerja + 在 + batas + 以下 berarti membatasi di bawah angka tertentu. Persen dibaca 百分之 dulu lalu angkanya (50% = bǎi fēn zhī wǔshí).",
        "examples": [
            ex("车速必须控制在每小时六十公里以下。", "Chēsù bìxū kòngzhì zài měi xiǎoshí liùshí gōnglǐ yǐxià.", "Kecepatan mobil harus dibatasi di bawah 60 km per jam."),
            ex("这里的费用必须控制在预算以内。", "Zhèlǐ de fèiyòng bìxū kòngzhì zài yùsuàn yǐnèi.", "Biaya di sini harus dijaga di dalam anggaran."),
        ],
    },
    10: {
        "pattern": "因此…… / 从……后就……",
        "gloss": "oleh karena itu … / mulai setelah … langsung …",
        "zh": "「因此」是书面版「所以」，承接前文原因；「从 + 时间 + 后就」强调从某个时间点起立即执行。",
        "id": "因此 adalah bentuk formal dari 所以 (oleh karena itu). Pola 从 + waktu + 后就 menekankan tindakan dimulai tepat setelah waktu tersebut.",
        "examples": [
            ex("今天下大雨，因此活动改到明天。", "Jīntiān xià dàyǔ, yīncǐ huódòng gǎidào míngtiān.", "Hari ini hujan deras, oleh karena itu acara dipindah ke besok."),
            ex("从下周一开始，我就每天早起跑步。", "Cóng xià zhōuyī kāishǐ, wǒ jiù měitiān zǎoqǐ pǎobù.", "Mulai Senin depan, saya akan bangun pagi dan lari setiap hari."),
        ],
    },
    11: {
        "pattern": "一 + 量词 + 非常……的事情",
        "gloss": "suatu hal yang sangat …",
        "zh": "「事情」配量词「件」，用来把前面整件事总结成一种感受：……是一件非常开心的事情。",
        "id": "Kata benda 事情 berpasangan dengan kata penggolong 件. Struktur ini sering dipakai untuk menyimpulkan perasaan terhadap suatu kegiatan: adalah suatu hal yang sangat ….",
        "examples": [
            ex("和老朋友见面是一件很开心的事情。", "Hé lǎo péngyou jiànmiàn shì yí jiàn hěn kāixīn de shìqing.", "Bertemu teman lama adalah hal yang sangat menyenangkan."),
            ex("学会一门外语是一件很有成就感的事情。", "Xuéhuì yì mén wàiyǔ shì yí jiàn hěn yǒu chéngjiùgǎn de shìqing.", "Menguasai satu bahasa asing adalah hal yang sangat membanggakan."),
        ],
    },
    12: {
        "pattern": "作为……",
        "gloss": "sebagai … (menyatakan peran / identitas)",
        "zh": "放在句首表明说话人或主语的身份，后面引出与该身份相符的感受或责任。",
        "id": "Diletakkan di awal kalimat untuk menegaskan identitas atau peran seseorang, lalu diikuti perasaan, pendapat, atau tanggung jawab yang sesuai dengan peran itu.",
        "examples": [
            ex("作为一名学生，认真学习很重要。", "Zuòwéi yì míng xuésheng, rènzhēn xuéxí hěn zhòngyào.", "Sebagai seorang pelajar, belajar dengan sungguh-sungguh sangat penting."),
            ex("作为朋友，我一定会帮你。", "Zuòwéi péngyou, wǒ yídìng huì bāng nǐ.", "Sebagai teman, saya pasti akan membantumu."),
        ],
    },
    13: {
        "pattern": "终于…… & 太 + 形容词 + 了",
        "gloss": "akhirnya … & sangat … sekali!",
        "zh": "「终于」表示盼望很久后终于实现；「太 + 形容词 + 了」是口语最常用的强烈感叹（太棒了、太好了、太辣了）。",
        "id": "终于 dipakai saat hal yang sudah lama dinanti akhirnya terwujud. 太 + kata sifat + 了 adalah ungkapan seru paling umum dalam bahasa lisan untuk menyatakan perasaan kuat.",
        "examples": [
            ex("等了两个小时，终于轮到我们了，太好了！", "Děng le liǎng ge xiǎoshí, zhōngyú lúndào wǒmen le, tài hǎo le!", "Setelah menunggu dua jam, akhirnya giliran kita, bagus sekali!"),
            ex("这家店的火锅太香了，下次还要来。", "Zhè jiā diàn de huǒguō tài xiāng le, xiàcì hái yào lái.", "Hotpot di restoran ini wangi sekali, lain kali harus datang lagi."),
        ],
    },
    14: {
        "pattern": "动词 + 次数 + 宾语（吃两到三次火锅）",
        "gloss": "urutan frekuensi: kata kerja + jumlah kali + objek",
        "zh": "中文表示「做某事几次」时，次数通常放在动词后面、普通名词宾语前面，和印尼语语序不同。",
        "id": "Dalam bahasa Mandarin, jumlah kali (动量补语) diletakkan SETELAH kata kerja dan SEBELUM objek benda umum: 吃 + 两次 + 火锅 (bukan 吃火锅两次). Urutannya berbeda dari bahasa Indonesia.",
        "examples": [
            ex("我每个星期去两次健身房。", "Wǒ měi ge xīngqī qù liǎng cì jiànshēnfáng.", "Saya pergi ke gym dua kali setiap minggu."),
            ex("这个电影太好看了，我看了三遍。", "Zhège diànyǐng tài hǎokàn le, wǒ kàn le sān biàn.", "Film ini bagus sekali, saya sudah menontonnya tiga kali."),
        ],
    },
    15: {
        "pattern": "时间段 + 没（有）+ 动词 + 了",
        "gloss": "sudah [lama waktu] tidak melakukan …",
        "zh": "否定句说「多久没做某事」时，时间段必须放在「没（有）+ 动词」前面，句尾加「了」表示持续到现在。",
        "id": "Pada kalimat negatif untuk menyatakan 'sudah sekian lama tidak …', durasi waktu diletakkan SEBELUM 没(有) + kata kerja, dan diakhiri 了 karena masih berlangsung hingga sekarang.",
        "examples": [
            ex("我半年没有回老家了。", "Wǒ bàn nián méiyǒu huí lǎojiā le.", "Saya sudah setengah tahun tidak pulang kampung."),
            ex("他三天没喝咖啡了，觉得很困。", "Tā sān tiān méi hē kāfēi le, juéde hěn kùn.", "Dia sudah tiga hari tidak minum kopi, jadi merasa sangat mengantuk."),
        ],
    },
    16: {
        "pattern": "确实……",
        "gloss": "memang benar / sungguh",
        "zh": "副词「确实」用来肯定前面说的情况或回应别人的看法，语气真诚、自然，口语和书面都常用。",
        "id": "Kata keterangan 确实 dipakai untuk membenarkan atau menegaskan suatu kenyataan dengan nada tulus dan alami, sering dipakai baik di percakapan maupun tulisan.",
        "examples": [
            ex("这家店的火锅确实很好吃。", "Zhè jiā diàn de huǒguō quèshí hěn hǎochī.", "Hotpot di restoran ini memang benar-benar enak."),
            ex("你说得对，这件事确实不容易。", "Nǐ shuō de duì, zhè jiàn shì quèshí bù róngyì.", "Kamu benar, hal ini memang tidak mudah."),
        ],
    },
    17: {
        "pattern": "位于…… / 向 + 对象 + 动词",
        "gloss": "terletak di … / kepada + pihak + kata kerja",
        "zh": "「位于 + 地点」是介绍位置的书面表达；「向 + 对象 + 动词」表示动作的方向对象（向部门签署、向老师请假）。",
        "id": "位于 + tempat adalah ungkapan formal untuk 'terletak di'. 向 + pihak + kata kerja menunjukkan arah/tujuan tindakan (seperti 'kepada …' dalam bahasa Indonesia).",
        "examples": [
            ex("我们公司位于雅加达市中心。", "Wǒmen gōngsī wèiyú Yǎjiādá shìzhōngxīn.", "Perusahaan kami terletak di pusat kota Jakarta."),
            ex("有问题可以随时向老师提问。", "Yǒu wèntí kěyǐ suíshí xiàng lǎoshī tíwèn.", "Kalau ada pertanyaan, boleh bertanya kepada guru kapan saja."),
        ],
    },
    18: {
        "pattern": "要求 + 人 + 做什么 & 并",
        "gloss": "mewajibkan / meminta seseorang melakukan … serta …",
        "zh": "「要求 + 某人 + 动词」构成兼语句；「并」在书面语中连接两个连续或并列的动词，比「和」更正式。",
        "id": "要求 + orang + tindakan berarti meminta/mewajibkan seseorang melakukan sesuatu. 并 adalah kata sambung formal untuk menggabungkan dua kata kerja (lebih formal dari 和/而且).",
        "examples": [
            ex("学校要求学生每天穿校服。", "Xuéxiào yāoqiú xuésheng měitiān chuān xiàofú.", "Sekolah mewajibkan siswa memakai seragam setiap hari."),
            ex("请填写表格并签上你的名字。", "Qǐng tiánxiě biǎogé bìng qiānshàng nǐ de míngzi.", "Silakan isi formulir dan bubuhkan tanda tanganmu."),
        ],
    },
    19: {
        "pattern": "也 + 必须 + 动词",
        "gloss": "juga harus … (urutan 也 selalu sebelum 必须)",
        "zh": "中文副词「也」一定要放在能愿动词「必须 / 要 / 可以」前面，不能说「必须也」。",
        "id": "Kata keterangan 也 (juga) WAJIB diletakkan sebelum kata bantu 必须 / 要 / 可以. Jadi katakan 也必须, bukan 必须也.",
        "examples": [
            ex("不仅员工要戴口罩，客人也必须戴口罩。", "Bùjǐn yuángōng yào dài kǒuzhào, kèrén yě bìxū dài kǒuzhào.", "Bukan hanya karyawan yang memakai masker, tamu juga harus memakai masker."),
            ex("明天很忙，我也必须早点出门。", "Míngtiān hěn máng, wǒ yě bìxū zǎodiǎn chūmén.", "Besok sangat sibuk, saya juga harus berangkat lebih pagi."),
        ],
    },
    20: {
        "pattern": "此外…… & 不得 + 动词",
        "gloss": "selain itu … & dilarang / tidak boleh … (formal)",
        "zh": "「此外」引出补充信息；「不得」是规章、公告里的正式否定，相当于口语的「不能 / 不许」。",
        "id": "此外 (selain itu) dipakai untuk menambah informasi baru. 不得 adalah bentuk larangan resmi pada aturan atau pengumuman, sepadan dengan 不能 (tidak boleh) dalam bahasa lisan.",
        "examples": [
            ex("这里免费提供茶水，此外还有水果。", "Zhèlǐ miǎnfèi tígōng cháshuǐ, cǐwài hái yǒu shuǐguǒ.", "Di sini disediakan teh gratis, selain itu juga ada buah."),
            ex("图书馆内不得大声说话。", "Túshūguǎn nèi bùdé dàshēng shuōhuà.", "Di dalam perpustakaan dilarang berbicara dengan suara keras."),
        ],
    },
    21: {
        "pattern": "是……的（加强肯定）",
        "gloss": "memang benar-benar … (penegasan nada)",
        "zh": "「是很重要的」比「很重要」语气更坚定，用来强调自己的观点或态度，日常对话里非常常见。",
        "id": "Struktur 是……的 dipakai untuk menegaskan pendapat atau sikap. 是很重要的 terasa lebih mantap dan meyakinkan dibandingkan 很重要 saja.",
        "examples": [
            ex("身体健康是很重要的。", "Shēntǐ jiànkāng shì hěn zhòngyào de.", "Kesehatan tubuh itu memang sangat penting."),
            ex("放心吧，他一定会准时到的。", "Fàngxīn ba, tā yídìng huì zhǔnshí dào de.", "Tenang saja, dia pasti akan datang tepat waktu."),
        ],
    },
    22: {
        "pattern": "在……的情况下才……",
        "gloss": "baru … dalam kondisi / setelah syarat … terpenuhi",
        "zh": "「……的情况下」表示前提条件，「才」强调只有满足前面条件后才会发生后面的动作。",
        "id": "……的情况下 menyatakan kondisi atau syarat tertentu, sedangkan 才 menegaskan bahwa tindakan berikutnya BARU dilakukan setelah syarat itu terpenuhi.",
        "examples": [
            ex("在保证质量的情况下，我们才能发货。", "Zài bǎozhèng zhìliàng de qíngkuàng xià, wǒmen cái néng fāhuò.", "Hanya dalam kondisi kualitas terjamin, kami baru bisa mengirim barang."),
            ex("作业写完了，你才可以看电视。", "Zuòyè xiěwán le, nǐ cái kěyǐ kàn diànshì.", "Setelah PR selesai dikerjakan, kamu baru boleh menonton TV."),
        ],
    },
    23: {
        "pattern": "用 + 工具 + 动词 & 同时",
        "gloss": "menggunakan + alat + kata kerja & sekaligus",
        "zh": "中文里工具状语放在动词前面（用体温枪测体温）；「同时」表示两个动作并行发生。",
        "id": "Dalam bahasa Mandarin, alat diletakkan SEBELUM kata kerja: 用 + alat + kata kerja (kebalikan urutan Indonesia: mengukur dengan termometer). 同时 berarti 'sekaligus / bersamaan'.",
        "examples": [
            ex("我喜欢用筷子吃面条。", "Wǒ xǐhuan yòng kuàizi chī miàntiáo.", "Saya suka makan mi menggunakan sumpit."),
            ex("她一边听音乐，同时练习写汉字。", "Tā yìbiān tīng yīnyuè, tóngshí liànxí xiě Hànzì.", "Dia mendengarkan musik sekaligus berlatih menulis aksara Mandarin."),
        ],
    },
}

# 重点词 + 高频词：印尼语用法说明 (noteId) + 带拼音与印尼语翻译的实用例句 (examples)
WORD_EXTRA = {
    "疫情": {
        "noteId": "Merujuk pada kondisi mewabahnya penyakit menular di masyarakat (seperti pandemi COVID-19).",
        "examples": [ex("疫情以后，很多人习惯戴口罩出门。", "Yìqíng yǐhòu, hěn duō rén xíguàn dài kǒuzhào chūmén.", "Setelah pandemi, banyak orang terbiasa memakai masker saat keluar rumah.")],
    },
    "影响": {
        "noteId": "Bisa sebagai kata benda (dampak/pengaruh) maupun kata kerja (memengaruhi). Sering dipakai dalam pola 受……的影响.",
        "examples": [ex("睡眠不足会影响第二天的工作。", "Shuìmián bùzú huì yǐngxiǎng dì-èr tiān de gōngzuò.", "Kurang tidur akan memengaruhi pekerjaan keesokan harinya.")],
    },
    "餐饮": {
        "noteId": "Gabungan 餐 (makan) + 饮 (minum), merujuk pada usaha rumah makan, kafe, dan restoran secara umum.",
        "examples": [ex("这条街上的餐饮店都很受欢迎。", "Zhè tiáo jiē shàng de cānyǐndiàn dōu hěn shòu huānyíng.", "Rumah makan di jalan ini semuanya sangat populer.")],
    },
    "行业": {
        "noteId": "Huruf 多音字 (banyak bunyi): di kata ini 行 dibaca háng (bidang/sektor), bukan xíng (berjalan).",
        "examples": [ex("他在互联网行业工作了五年。", "Tā zài hùliánwǎng hángyè gōngzuò le wǔ nián.", "Dia sudah bekerja di industri internet selama lima tahun.")],
    },
    "停业": {
        "noteId": "Berhenti beroperasi sementara atau tutup usaha (lawannya 营业 yíngyè = buka/beroperasi).",
        "examples": [ex("因为装修，这家店停业一周。", "Yīnwèi zhuāngxiū, zhè jiā diàn tíngyè yì zhōu.", "Karena renovasi, toko ini tutup sementara selama seminggu.")],
    },
    "长达": {
        "noteId": "Menekankan bahwa durasi waktu atau jaraknya terasa sangat panjang (gaya berita/formal).",
        "examples": [ex("这次会议长达三个小时。", "Zhè cì huìyì chángdá sān ge xiǎoshí.", "Rapat kali ini berlangsung selama tiga jam penuh.")],
    },
    "部分": {
        "noteId": "Menyatakan sebagian dari keseluruhan (tidak semuanya), diletakkan sebelum kata benda.",
        "examples": [ex("周末部分商场会延长营业时间。", "Zhōumò bùfen shāngchǎng huì yáncháng yíngyè shíjiān.", "Saat akhir pekan, sebagian mal memperpanjang jam buka.")],
    },
    "恢复": {
        "noteId": "Kembali ke kondisi normal atau seperti semula (seperti kesehatan, layanan, atau aktivitas).",
        "examples": [ex("休息了两天，他的身体已经恢复了。", "Xiūxi le liǎng tiān, tā de shēntǐ yǐjīng huīfù le.", "Setelah istirahat dua hari, badannya sudah pulih.")],
    },
    "堂食": {
        "noteId": "Makan langsung di tempat (dine-in), kebalikan dari 外卖 wàimài (pesan antar) dan 打包 dǎbāo (bungkus bawa pulang).",
        "examples": [ex("请问您是堂食还是打包？", "Qǐngwèn nín shì tángshí háishi dǎbāo?", "Permisi, Anda makan di tempat atau dibungkus?")],
    },
    "火锅": {
        "noteId": "Hidangan khas Tiongkok (terutama Chongqing & Sichuan) berupa kuah panas di tengah meja untuk memasak daging dan sayur.",
        "examples": [ex("下雨天和朋友一起吃火锅最舒服了。", "Xiàyǔtiān hé péngyou yìqǐ chī huǒguō zuì shūfu le.", "Hari hujan makan hotpot bersama teman paling nikmat.")],
    },
    "火锅店": {
        "noteId": "Kata 店 (diàn) berarti toko/restoran: 火锅店 (restoran hotpot), 咖啡店 (kedai kopi), 书店 (toko buku).",
        "examples": [ex("学校附近新开了一家火锅店。", "Xuéxiào fùjìn xīn kāi le yì jiā huǒguōdiàn.", "Di dekat sekolah baru buka sebuah restoran hotpot.")],
    },
    "亲朋好友": {
        "noteId": "Ungkapan empat aksara (成语) yang berarti sanak saudara dan sahabat karib; sangat umum saat liburan atau perayaan.",
        "examples": [ex("过年的时候，大家会和亲朋好友聚在一起。", "Guònián de shíhou, dàjiā huì hé qīnpéng hǎoyǒu jù zài yìqǐ.", "Saat Tahun Baru Imlek, semua berkumpul bersama keluarga dan sahabat.")],
    },
    "顿": {
        "noteId": "Kata penggolong khusus untuk hitungan makan (吃一顿饭, 吃一顿火锅).",
        "examples": [ex("谢谢你请我吃这顿晚饭！", "Xièxie nǐ qǐng wǒ chī zhè dùn wǎnfàn!", "Terima kasih sudah mentraktir saya makan malam ini!")],
    },
    "久违": {
        "noteId": "Dipakai untuk hal atau orang yang sudah sangat lama tidak ditemui/dinikmati dan terasa dirindukan.",
        "examples": [ex("下了一周的雨，今天终于见到了久违的太阳。", "Xià le yì zhōu de yǔ, jīntiān zhōngyú jiàndào le jiǔwéi de tàiyáng.", "Setelah seminggu hujan, hari ini akhirnya bertemu matahari yang lama dirindukan.")],
    },
    "开心": {
        "noteId": "Perasaan senang atau gembira dalam percakapan sehari-hari (sinonim 高兴 gāoxìng).",
        "examples": [ex("收到你的消息，我特别开心。", "Shōudào nǐ de xiāoxi, wǒ tèbié kāixīn.", "Menerima kabarmu, saya senang sekali.")],
    },
    "事情": {
        "noteId": "Kata penggolongnya adalah 件 (jiàn): 一件事情 (satu hal/urusan).",
        "examples": [ex("我有一件重要的事情想告诉你。", "Wǒ yǒu yí jiàn zhòngyào de shìqing xiǎng gàosu nǐ.", "Saya punya satu hal penting yang ingin saya beri tahu kepadamu.")],
    },
    "第一天": {
        "noteId": "第 + angka membentuk bilangan urutan (pertama, kedua, dst.).",
        "examples": [ex("今天是我上班的第一天，有点紧张。", "Jīntiān shì wǒ shàngbān de dì-yī tiān, yǒudiǎn jǐnzhāng.", "Hari ini adalah hari pertama saya bekerja, agak gugup.")],
    },
    "当天": {
        "noteId": "Aksara 当 di sini dibaca nada 4 (dàng), artinya 'pada hari itu juga'.",
        "examples": [ex("我们在网上订了票，当天就出发了。", "Wǒmen zài wǎngshàng dìng le piào, dàngtiān jiù chūfā le.", "Kami pesan tiket online dan langsung berangkat hari itu juga.")],
    },
    "陆续": {
        "noteId": "Menggambarkan sesuatu yang terjadi berurutan satu demi satu (tidak sekaligus pada detik yang sama).",
        "examples": [ex("早上八点，同学们陆续走进教室。", "Zǎoshang bā diǎn, tóngxuémen lùxù zǒujìn jiàoshì.", "Pukul delapan pagi, para siswa mulai masuk ke kelas satu per satu.")],
    },
    "客人": {
        "noteId": "Bisa berarti tamu di rumah maupun pelanggan di restoran/hotel.",
        "examples": [ex("周末餐厅里客人很多，需要提前订位。", "Zhōumò cāntīng lǐ kèrén hěn duō, xūyào tíqián dìngwèi.", "Akhir pekan tamu di restoran sangat banyak, perlu pesan meja dulu.")],
    },
    "排队": {
        "noteId": "Kata kerja pisah-gabung (离合词): bisa disisipi kata di tengah, misalnya 排很长的队 (antre panjang sekali).",
        "examples": [ex("这家面包店很有名，每天都要排队。", "Zhè jiā miànbāodiàn hěn yǒumíng, měitiān dōu yào páiduì.", "Toko roti ini sangat terkenal, setiap hari harus antre.")],
    },
    "根据": {
        "noteId": "Dipakai di awal frasa untuk menyebutkan dasar aturan, laporan, atau data: 根据…… (berdasarkan …).",
        "examples": [ex("根据天气预报，明天可能会下雨。", "Gēnjù tiānqì yùbào, míngtiān kěnéng huì xiàyǔ.", "Berdasarkan prakiraan cuaca, besok kemungkinan akan hujan.")],
    },
    "防控": {
        "noteId": "Singkatan resmi dari 预防 (pencegahan) + 控制 (pengendalian), sangat sering muncul di berita kesehatan.",
        "examples": [ex("大家都要配合社区的防控工作。", "Dàjiā dōu yào pèihé shèqū de fángkòng gōngzuò.", "Semua orang perlu bekerja sama dengan upaya pencegahan di lingkungan.")],
    },
    "要求": {
        "noteId": "Bisa menjadi kata benda (persyaratan/ketentuan) atau kata kerja (meminta/mewajibkan).",
        "examples": [ex("这份工作要求会说中文和印尼语。", "Zhè fèn gōngzuò yāoqiú huì shuō Zhōngwén hé Yìnníyǔ.", "Pekerjaan ini mensyaratkan bisa berbahasa Mandarin dan Indonesia.")],
    },
    "首先": {
        "noteId": "Menandai langkah atau poin pertama; sering berpasangan dengan 然后 (lalu) dan 最后 (terakhir).",
        "examples": [ex("首先，请大家打开课本第十页。", "Shǒuxiān, qǐng dàjiā dǎkāi kèběn dì-shí yè.", "Pertama-tama, silakan buka buku pelajaran halaman 10.")],
    },
    "体温": {
        "noteId": "Suhu badan manusia (体 = tubuh, 温 = suhu); sering dipakai bersama 测体温 (mengukur suhu tubuh).",
        "examples": [ex("你的体温正常，没有发烧。", "Nǐ de tǐwēn zhèngcháng, méiyǒu fāshāo.", "Suhu tubuhmu normal, tidak demam.")],
    },
    "测量": {
        "noteId": "Mengukur secara lebih formal (suhu, tinggi, jarak); dalam percakapan sehari-hari sering disingkat 测 (cè).",
        "examples": [ex("进医院前要先测量体温。", "Jìn yīyuàn qián yào xiān cèliáng tǐwēn.", "Sebelum masuk rumah sakit harus mengukur suhu tubuh dulu.")],
    },
    "消毒": {
        "noteId": "Membersihkan kuman/virus dengan cairan disinfektan atau alkohol.",
        "examples": [ex("饭前记得洗手，或者用酒精消毒。", "Fànqián jìde xǐshǒu, huòzhě yòng jiǔjīng xiāodú.", "Sebelum makan ingat cuci tangan atau disinfeksi dengan alkohol.")],
    },
    "然后": {
        "noteId": "Kata sambung urutan waktu yang paling sering dipakai sehari-hari: 'lalu / kemudian'.",
        "examples": [ex("我们先去喝咖啡，然后去看电影。", "Wǒmen xiān qù hē kāfēi, ránhòu qù kàn diànyǐng.", "Kita minum kopi dulu, lalu pergi menonton film.")],
    },
    "最后": {
        "noteId": "Menandai bagian atau langkah penutup: 'terakhir / akhirnya'.",
        "examples": [ex("最后，祝大家旅途愉快！", "Zuìhòu, zhù dàjiā lǚtú yúkuài!", "Terakhir, semoga perjalanan kalian semua menyenangkan!")],
    },
    "登记": {
        "noteId": "Mencatat data diri di meja resepsionis, hotel, rumah sakit, atau pintu masuk.",
        "examples": [ex("进大楼的时候请在前台登记一下。", "Jìn dàlóu de shíhou qǐng zài qiántái dēngjì yíxià.", "Saat masuk gedung, silakan mendaftar dulu di meja resepsionis.")],
    },
    "出示": {
        "noteId": "Lebih formal daripada 给……看; khusus dipakai untuk memperlihatkan dokumen, KTP, tiket, atau kode QR.",
        "examples": [ex("过安检时请出示您的护照和登机牌。", "Guò ānjiǎn shí qǐng chūshì nín de hùzhào hé dēngjīpái.", "Saat pemeriksaan keamanan, harap tunjukkan paspor dan boarding pass Anda.")],
    },
    "渝康码": {
        "noteId": "渝 (Yú) adalah singkatan nama Kota Chongqing; 渝康码 adalah kode QR kesehatan setempat selama masa pandemi.",
        "examples": [ex("请打开手机，出示一下渝康码。", "Qǐng dǎkāi shǒujī, chūshì yíxià Yúkāngmǎ.", "Silakan buka ponsel dan tunjukkan kode kesehatan Chongqing.")],
    },
    "工作人员": {
        "noteId": "Sebutan umum dan sopan untuk petugas atau staf di stasiun, restoran, mal, atau acara.",
        "examples": [ex("找不到入口的话，可以问工作人员。", "Zhǎobudào rùkǒu de huà, kěyǐ wèn gōngzuò rényuán.", "Kalau tidak ketemu pintu masuknya, boleh tanya petugas.")],
    },
    "就餐": {
        "noteId": "Bentuk tertulis/formal dari 吃饭 (makan), sering dipakai di pengumuman restoran atau hotel.",
        "examples": [ex("祝您在这里就餐愉快！", "Zhù nín zài zhèlǐ jiùcān yúkuài!", "Selamat menikmati hidangan Anda di sini!")],
    },
    "非常": {
        "noteId": "Kata penguat 'sangat', diletakkan tepat sebelum kata sifat atau kata kerja perasaan (非常喜欢).",
        "examples": [ex("印尼的炒饭非常好吃。", "Yìnní de chǎofàn fēicháng hǎochī.", "Nasi goreng Indonesia sangat enak.")],
    },
    "晚上": {
        "noteId": "Waktu malam (sekitar pukul 18.00 ke atas); 晚上好 = selamat malam.",
        "examples": [ex("你今天晚上有空吗？", "Nǐ jīntiān wǎnshang yǒukòng ma?", "Malam ini kamu ada waktu luang?")],
    },
    "该": {
        "noteId": "Gaya berita/formal untuk 'tersebut / itu' (该火锅店 = 这家火锅店).",
        "examples": [ex("该公司在印尼有三家分公司。", "Gāi gōngsī zài Yìnní yǒu sān jiā fēngōngsī.", "Perusahaan tersebut memiliki tiga kantor cabang di Indonesia.")],
    },
    "位": {
        "noteId": "Kata penggolong sopan untuk orang (lebih halus daripada 个), umum dipakai di layanan tamu.",
        "examples": [ex("这位是我们的中文老师。", "Zhè wèi shì wǒmen de Zhōngwén lǎoshī.", "Beliau ini adalah guru bahasa Mandarin kami.")],
    },
    "入座率": {
        "noteId": "率 di sini dibaca lǜ (tingkat/persentase): 入座率 = persentase kursi yang terisi.",
        "examples": [ex("今天晚上餐厅的入座率很高。", "Jīntiān wǎnshang cāntīng de rùzuòlǜ hěn gāo.", "Malam ini tingkat keterisian kursi restoran sangat tinggi.")],
    },
    "必须": {
        "noteId": "Menyatakan kewajiban yang tidak bisa ditawar ('wajib / harus'), lebih kuat daripada 要.",
        "examples": [ex("明天的考试你必须准时参加。", "Míngtiān de kǎoshì nǐ bìxū zhǔnshí cānjiā.", "Ujian besok kamu harus ikut tepat waktu.")],
    },
    "控制": {
        "noteId": "Mengendalikan atau membatasi agar tetap berada dalam batas tertentu (waktu, biaya, emosi, jumlah).",
        "examples": [ex("我想减肥，所以要控制吃甜食。", "Wǒ xiǎng jiǎnféi, suǒyǐ yào kòngzhì chī tiánshí.", "Saya mau diet, jadi harus membatasi makan makanan manis.")],
    },
    "以下": {
        "noteId": "Diletakkan SETELAH angka/batas: 50%以下 = di bawah 50%, 十岁以下 = di bawah 10 tahun.",
        "examples": [ex("五岁以下的小朋友可以免费入场。", "Wǔ suì yǐxià de xiǎopéngyou kěyǐ miǎnfèi rùchǎng.", "Anak di bawah 5 tahun boleh masuk gratis.")],
    },
    "因此": {
        "noteId": "Versi formal dari 所以 (oleh karena itu), umum dipakai di berita, laporan, dan ujian HSK.",
        "examples": [ex("他每天坚持练习，因此进步很快。", "Tā měitiān jiānchí liànxí, yīncǐ jìnbù hěn kuài.", "Dia tekun berlatih setiap hari, oleh karena itu kemajuannya sangat cepat.")],
    },
    "决定": {
        "noteId": "Bisa jadi kata kerja (memutuskan) atau kata benda (keputusan): 做一个决定.",
        "examples": [ex("我决定明年去中国留学。", "Wǒ juédìng míngnián qù Zhōngguó liúxué.", "Saya memutuskan tahun depan kuliah ke Tiongkok.")],
    },
    "停止": {
        "noteId": "Berhenti atau menghentikan suatu kegiatan/layanan (lebih lengkap dan resmi dari 停).",
        "examples": [ex("雨终于停止了，我们可以出门了。", "Yǔ zhōngyú tíngzhǐ le, wǒmen kěyǐ chūmén le.", "Hujannya akhirnya berhenti, kita sudah bisa keluar.")],
    },
    "预约": {
        "noteId": "Membuat janji atau reservasi terlebih dahulu (restoran, dokter, potong rambut).",
        "examples": [ex("去这家医院看病需要提前预约。", "Qù zhè jiā yīyuàn kànbìng xūyào tíqián yùyuē.", "Berobat ke rumah sakit ini perlu membuat janji sebelumnya.")],
    },
    "成功": {
        "noteId": "Berhasil mencapai tujuan; sering mengikuti kata kerja: 预约成功 (reservasi berhasil), 付款成功 (pembayaran berhasil).",
        "examples": [ex("祝贺你，面试成功了！", "Zhùhè nǐ, miànshì chénggōng le!", "Selamat ya, wawancaramu berhasil!")],
    },
    "作为": {
        "noteId": "Menunjukkan kapasitas, peran, atau status seseorang: 作为 + peran.",
        "examples": [ex("作为队长，他一直很照顾大家。", "Zuòwéi duìzhǎng, tā yìzhí hěn zhàogù dàjiā.", "Sebagai ketua tim, dia selalu sangat memperhatikan semua orang.")],
    },
    "难受": {
        "noteId": "Tidak nyaman baik secara fisik (sakit/mual) maupun perasaan (sedih/tersiksa karena rindu sesuatu).",
        "examples": [ex("我今天感冒了，嗓子很难受。", "Wǒ jīntiān gǎnmào le, sǎngzi hěn nánshòu.", "Hari ini saya flu, tenggorokan terasa sangat tidak enak.")],
    },
    "终于": {
        "noteId": "Dipakai saat sesuatu terjadi setelah penantian atau usaha yang lama ('akhirnya').",
        "examples": [ex("学了一年中文，我终于能看懂短新闻了。", "Xué le yì nián Zhōngwén, wǒ zhōngyú néng kàndǒng duǎn xīnwén le.", "Setelah setahun belajar Mandarin, saya akhirnya bisa paham berita pendek.")],
    },
    "尝": {
        "noteId": "Mencicipi rasa makanan/minuman; sering diulang menjadi 尝尝 (coba cicipi).",
        "examples": [ex("这道菜是我做的，你快尝尝吧！", "Zhè dào cài shì wǒ zuò de, nǐ kuài chángchang ba!", "Masakan ini buatan saya, ayo cepat cicipi!")],
    },
    "感觉": {
        "noteId": "Bisa sebagai kata benda (rasa/sensasi) maupun kata kerja (merasa).",
        "examples": [ex("好久没见到大家，感觉特别亲切。", "Hǎojiǔ méi jiàndào dàjiā, gǎnjué tèbié qīnqiè.", "Sudah lama tidak bertemu semua, rasanya hangat sekali.")],
    },
    "太棒了": {
        "noteId": "Ungkapan pujian lisan yang sangat populer: 'keren banget / mantap sekali!'.",
        "examples": [ex("你考过 HSK 四级了？太棒了！", "Nǐ kǎoguò HSK sì jí le? Tài bàng le!", "Kamu lulus HSK 4? Keren banget!")],
    },
    "以前": {
        "noteId": "Bisa berdiri sendiri ('dulu') atau mengikuti kegiatan/waktu ('sebelum …': 吃饭以前).",
        "examples": [ex("我以前不太敢说中文，现在好多了。", "Wǒ yǐqián bú tài gǎn shuō Zhōngwén, xiànzài hǎo duō le.", "Dulu saya kurang berani bicara Mandarin, sekarang sudah jauh lebih baik.")],
    },
    "星期": {
        "noteId": "Minggu (7 hari); 星期一 s.d. 星期六 = Senin–Sabtu, 星期天/星期日 = Minggu.",
        "examples": [ex("我们下个星期三开会。", "Wǒmen xià ge xīngqīsān kāihuì.", "Kita rapat hari Rabu minggu depan.")],
    },
    "最低": {
        "noteId": "Paling rendah atau paling sedikit (lawannya 最高 zuìgāo = paling tinggi).",
        "examples": [ex("今天的最低气温是二十度。", "Jīntiān de zuìdī qìwēn shì èrshí dù.", "Suhu terendah hari ini adalah 20 derajat.")],
    },
    "次": {
        "noteId": "Kata penggolong jumlah kejadian/frekuensi: 第一次 (pertama kali), 两次 (dua kali).",
        "examples": [ex("这是我第一次来重庆旅游。", "Zhè shì wǒ dì-yī cì lái Chóngqìng lǚyóu.", "Ini pertama kalinya saya berwisata ke Chongqing.")],
    },
    "现在": {
        "noteId": "Menunjukkan waktu saat ini ('sekarang'), biasanya diletakkan di awal kalimat atau sebelum kata kerja.",
        "examples": [ex("请问现在几点了？", "Qǐngwèn xiànzài jǐ diǎn le?", "Permisi, sekarang pukul berapa?")],
    },
    "确实": {
        "noteId": "Menegaskan bahwa suatu hal benar adanya ('memang benar / sungguh').",
        "examples": [ex("重庆的火锅确实又麻又辣。", "Chóngqìng de huǒguō quèshí yòu má yòu là.", "Hotpot Chongqing memang benar-benar pedas dan menggigit.")],
    },
    "位于": {
        "noteId": "Bentuk formal dari 在 untuk menyebutkan lokasi geografis sebuah tempat/bangunan.",
        "examples": [ex("这座博物馆位于老城区。", "Zhè zuò bówùguǎn wèiyú lǎochéngqū.", "Museum ini terletak di kawasan kota tua.")],
    },
    "通知": {
        "noteId": "Bisa kata benda (pemberitahuan/surat edaran) atau kata kerja (memberi tahu secara resmi).",
        "examples": [ex("如果时间有变化，我会提前通知你。", "Rúguǒ shíjiān yǒu biànhuà, wǒ huì tíqián tōngzhī nǐ.", "Kalau waktunya berubah, saya akan memberi tahumu lebih awal.")],
    },
    "当地": {
        "noteId": "Mengacu pada wilayah atau daerah tempat kejadian tersebut berada ('setempat / lokal').",
        "examples": [ex("去旅游的时候，我最喜欢吃当地的小吃。", "Qù lǚyóu de shíhou, wǒ zuì xǐhuan chī dāngdì de xiǎochī.", "Saat berwisata, saya paling suka makan jajanan lokal.")],
    },
    "签署": {
        "noteId": "Menandatangani dokumen resmi, kontrak, atau perjanjian (lebih formal dari 签字 qiānzì).",
        "examples": [ex("双方昨天正式签署了合作协议。", "Shuāngfāng zuótiān zhèngshì qiānshǔ le hézuò xiéyì.", "Kedua pihak kemarin resmi menandatangani perjanjian kerja sama.")],
    },
    "全面": {
        "noteId": "Menyeluruh, mencakup semua bagian tanpa ada yang terlewat.",
        "examples": [ex("出发前我们要做一次全面的检查。", "Chūfā qián wǒmen yào zuò yí cì quánmiàn de jiǎnchá.", "Sebelum berangkat kita harus melakukan pemeriksaan menyeluruh.")],
    },
    "员工": {
        "noteId": "Karyawan atau pegawai perusahaan/toko.",
        "examples": [ex("这家公司的员工都很热情。", "Zhè jiā gōngsī de yuángōng dōu hěn rèqíng.", "Karyawan di perusahaan ini semuanya sangat ramah.")],
    },
    "佩戴": {
        "noteId": "Lebih formal daripada 戴 (dài); dipakai untuk masker, kartu identitas, lencana, atau sabuk pengaman.",
        "examples": [ex("进入实验室必须佩戴护目镜。", "Jìnrù shíyànshì bìxū pèidài hùmùjìng.", "Masuk laboratorium wajib memakai kacamata pelindung.")],
    },
    "口罩": {
        "noteId": "Masker pelindung wajah; kata kerjanya 戴口罩 (memakai masker) atau 佩戴口罩 (formal).",
        "examples": [ex("空气不好的时候记得戴口罩。", "Kōngqì bù hǎo de shíhou jìde dài kǒuzhào.", "Saat kualitas udara kurang baik, ingat pakai masker.")],
    },
    "一次性": {
        "noteId": "Perubahan nada (变调): 一 di depan nada 4 (次 cì) dibaca nada 2 → yícìxìng (sekali pakai).",
        "examples": [ex("请少用一次性塑料袋，保护环境。", "Qǐng shǎo yòng yícìxìng sùliàodài, bǎohù huánjìng.", "Kurangi pemakaian kantong plastik sekali pakai demi menjaga lingkungan.")],
    },
    "手套": {
        "noteId": "Sarung tangan (手 = tangan, 套 = sarung); kata kerjanya 戴手套.",
        "examples": [ex("冬天很冷，出门要戴手套。", "Dōngtiān hěn lěng, chūmén yào dài shǒutào.", "Musim dingin sangat dingin, keluar rumah harus memakai sarung tangan.")],
    },
    "接受": {
        "noteId": "Menerima atau menjalani (pemeriksaan, saran, wawancara, tawaran).",
        "examples": [ex("谢谢你的建议，我很愿意接受。", "Xièxie nǐ de jiànyì, wǒ hěn yuànyì jiēshòu.", "Terima kasih atas saranmu, saya sangat bersedia menerimanya.")],
    },
    "此外": {
        "noteId": "Kata sambung formal di awal kalimat untuk menambahkan poin lain ('selain itu').",
        "examples": [ex("她会说中文和英语，此外还会一点日语。", "Tā huì shuō Zhōngwén hé Yīngyǔ, cǐwài hái huì yìdiǎn Rìyǔ.", "Dia bisa berbahasa Mandarin dan Inggris, selain itu bisa sedikit bahasa Jepang.")],
    },
    "严格": {
        "noteId": "Ketat atau disiplin (aturan, guru, standar kualitas).",
        "examples": [ex("我们的老师要求很严格，但对学生很好。", "Wǒmen de lǎoshī yāoqiú hěn yángé, dàn duì xuésheng hěn hǎo.", "Guru kami tuntutannya ketat, tetapi sangat baik kepada murid.")],
    },
    "按照": {
        "noteId": "Sesuai dengan aturan, jadwal, atau langkah: 按照 + aturan + kata kerja.",
        "examples": [ex("请大家按照顺序排队上车。", "Qǐng dàjiā ànzhào shùnxù páiduì shàngchē.", "Silakan semuanya antre naik bus sesuai urutan.")],
    },
    "距离": {
        "noteId": "Jarak fisik maupun jarak waktu (保持距离 = menjaga jarak).",
        "examples": [ex("排队的时候请保持一米的安全距离。", "Páiduì de shíhou qǐng bǎochí yì mǐ de ānquán jùlí.", "Saat mengantre harap jaga jarak aman satu meter.")],
    },
    "超过": {
        "noteId": "Melebihi batas jumlah, waktu, atau kapasitas.",
        "examples": [ex("行李的重量不能超过二十公斤。", "Xíngli de zhòngliàng bù néng chāoguò èrshí gōngjīn.", "Berat bagasi tidak boleh melebihi 20 kilogram.")],
    },
    "重要": {
        "noteId": "Penting; sering dipakai bersama 很 / 非常 (非常重要 = sangat penting).",
        "examples": [ex("每天复习十分钟非常重要。", "Měitiān fùxí shí fēnzhōng fēicháng zhòngyào.", "Mengulang pelajaran sepuluh menit setiap hari sangat penting.")],
    },
    "因为": {
        "noteId": "Menyatakan sebab ('karena'); sering berpasangan dengan 所以 (karena …, maka …).",
        "examples": [ex("因为明天要早起，所以我今晚早点睡。", "Yīnwèi míngtiān yào zǎoqǐ, suǒyǐ wǒ jīnwǎn zǎodiǎn shuì.", "Karena besok harus bangun pagi, jadi malam ini saya tidur lebih awal.")],
    },
    "损失": {
        "noteId": "Kerugian (uang, barang, waktu); bisa sebagai kata benda atau kata kerja.",
        "examples": [ex("这次台风给当地带来了不小的损失。", "Zhè cì táifēng gěi dāngdì dàilái le bùxiǎo de sǔnshī.", "Topan kali ini menimbulkan kerugian yang cukup besar bagi daerah setempat.")],
    },
    "但是": {
        "noteId": "Kata sambung pertentangan ('tetapi / namun'), sering berpasangan dengan 虽然 (meskipun … tetapi …).",
        "examples": [ex("中文虽然有点难，但是很有意思。", "Zhōngwén suīrán yǒudiǎn nán, dànshì hěn yǒu yìsi.", "Meskipun bahasa Mandarin agak sulit, tetapi sangat menarik.")],
    },
    "预防": {
        "noteId": "Mencegah sebelum masalah atau penyakit terjadi (做好预防工作 = melakukan langkah pencegahan).",
        "examples": [ex("勤洗手可以有效预防感冒。", "Qín xǐshǒu kěyǐ yǒuxiào yùfáng gǎnmào.", "Rajin mencuci tangan dapat mencegah flu secara efektif.")],
    },
    "保证": {
        "noteId": "Menjamin atau memastikan sesuatu pasti terpenuhi; bisa juga berarti 'berjanji'.",
        "examples": [ex("我保证以后不再迟到了。", "Wǒ bǎozhèng yǐhòu bú zài chídào le.", "Saya berjanji tidak akan terlambat lagi.")],
    },
    "安全": {
        "noteId": "Aman (kata sifat) atau keamanan (kata benda); 路上注意安全 = hati-hati di jalan.",
        "examples": [ex("晚上一个人回家，路上注意安全。", "Wǎnshang yí ge rén huíjiā, lùshang zhùyì ānquán.", "Pulang sendirian malam hari, hati-hati di jalan ya.")],
    },
    "情况": {
        "noteId": "Kondisi, keadaan, atau situasi; sering dipakai dalam frasa 在……的情况下 (dalam kondisi …).",
        "examples": [ex("最近你的学习情况怎么样？", "Zuìjìn nǐ de xuéxí qíngkuàng zěnmeyàng?", "Bagaimana perkembangan belajarmu belakangan ini?")],
    },
    "才": {
        "noteId": "Menegaskan syarat ('baru boleh / baru bisa setelah syarat terpenuhi') atau terasa lambat ('baru sekarang').",
        "examples": [ex("吃饱了饭，才有力气干活。", "Chībǎo le fàn, cái yǒu lìqi gànhuó.", "Sudah makan kenyang, baru punya tenaga untuk bekerja.")],
    },
    "体温枪": {
        "noteId": "体温 (suhu tubuh) + 枪 (senapan/pistol): termometer inframerah berbentuk seperti pistol.",
        "examples": [ex("保安拿着体温枪给每个人测体温。", "Bǎo'ān názhe tǐwēnqiāng gěi měi ge rén cè tǐwēn.", "Satpam memegang termometer tembak untuk mengukur suhu setiap orang.")],
    },
    "同时": {
        "noteId": "Menyatakan dua kegiatan atau sifat terjadi pada waktu bersamaan ('sekaligus / bersamaan').",
        "examples": [ex("看视频学中文很轻松，同时也能练听力。", "Kàn shìpín xué Zhōngwén hěn qīngsōng, tóngshí yě néng liàn tīnglì.", "Belajar Mandarin lewat video terasa santai, sekaligus bisa melatih menyimak.")],
    },
    # 其他带中文说明的高频词：补上印尼语说明与例句
    "的": {
        "noteId": "Partikel penghubung keterangan & kepemilikan. Ingat: di Mandarin keterangan diletakkan SEBELUM kata benda (久违的火锅 = hotpot yang lama dirindukan).",
        "examples": [ex("这是我最喜欢的中文歌。", "Zhè shì wǒ zuì xǐhuan de Zhōngwén gē.", "Ini adalah lagu Mandarin yang paling saya sukai.")],
    },
    "一": {
        "noteId": "Perubahan nada (变调): berdiri sendiri dibaca yī; sebelum nada 4 dibaca yí (一个 yí ge); sebelum nada 1/2/3 dibaca yì (一天 yì tiān).",
        "examples": [ex("我要一杯冰咖啡和一份炒面。", "Wǒ yào yì bēi bīng kāfēi hé yí fèn chǎomiàn.", "Saya mau segelas es kopi dan seporsi mi goreng.")],
    },
    "没": {
        "noteId": "Singkatan dari 没有, dipakai untuk menyangkal kejadian lampau atau kepemilikan (bukan untuk masa depan/kebiasaan).",
        "examples": [ex("我今天早上没吃早饭。", "Wǒ jīntiān zǎoshang méi chī zǎofàn.", "Pagi ini saya tidak sarapan.")],
    },
    "进行": {
        "noteId": "Kata kerja formal diikuti kata kerja dua suku kata: 进行登记 = 登记, 进行讨论 = 讨论.",
        "examples": [ex("比赛将在明天上午九点进行。", "Bǐsài jiāng zài míngtiān shàngwǔ jiǔ diǎn jìnxíng.", "Pertandingan akan berlangsung besok pukul 9 pagi.")],
    },
    "由": {
        "noteId": "Kata depan formal untuk menyebut pelaku ('oleh'), mirip bentuk pasif bahasa Indonesia.",
        "examples": [ex("这个问题由我来回答。", "Zhège wèntí yóu wǒ lái huídá.", "Pertanyaan ini biar saya yang menjawab.")],
    },
    "不得": {
        "noteId": "Larangan resmi ('dilarang / tidak diperbolehkan') pada peraturan; bentuk lisannya 不能.",
        "examples": [ex("未经允许，不得拍照。", "Wèijīng yǔnxǔ, bùdé pāizhào.", "Tanpa izin, dilarang mengambil foto.")],
    },
    "重庆": {
        "noteId": "Kota besar di barat daya Tiongkok, terkenal dengan hotpot pedas dan pemandangan kota pegunungannya.",
        "examples": [ex("有机会我一定要去重庆吃正宗火锅。", "Yǒu jīhuì wǒ yídìng yào qù Chóngqìng chī zhèngzōng huǒguō.", "Kalau ada kesempatan saya pasti mau ke Chongqing makan hotpot asli.")],
    },
    "重庆人": {
        "noteId": "Nama tempat + 人 = orang dari daerah itu (印尼人 orang Indonesia, 雅加达人 orang Jakarta).",
        "examples": [ex("很多重庆人非常喜欢吃辣。", "Hěn duō Chóngqìngrén fēicháng xǐhuan chī là.", "Banyak orang Chongqing sangat suka makan pedas.")],
    },
    "就是说": {
        "noteId": "Ungkapan lisan untuk menjelaskan maksud ('maksudnya / artinya'), kadang hanya sebagai jeda bicara.",
        "examples": [ex("也就是说，我们明天不用早起了。", "Yě jiùshì shuō, wǒmen míngtiān búyòng zǎoqǐ le.", "Artinya, besok kita tidak perlu bangun pagi.")],
    },
    "来说": {
        "noteId": "Selalu berpasangan dengan 对 atau 对于: 对于我来说 = bagi saya / menurut saya.",
        "examples": [ex("对我来说，每天听中文很有帮助。", "Duì wǒ lái shuō, měitiān tīng Zhōngwén hěn yǒu bāngzhù.", "Bagi saya, mendengarkan Mandarin setiap hari sangat membantu.")],
    },
    "多": {
        "noteId": "Setelah angka/satuan berarti 'lebih sedikit dari angka itu': 十多个人 (lebih dari 10 orang), 三十多岁 (30-an tahun).",
        "examples": [ex("这件衣服两百多块钱。", "Zhè jiàn yīfu liǎngbǎi duō kuài qián.", "Baju ini harganya dua ratus yuan lebih.")],
    },
    "50%": {
        "noteId": "Cara baca persen dalam bahasa Mandarin: 百分之 (bǎi fēn zhī) dulu, baru angkanya → 百分之五十.",
        "examples": [ex("今天店里的商品打折，便宜了50%。", "Jīntiān diànlǐ de shāngpǐn dǎzhé, piányi le bǎi fēn zhī wǔshí.", "Hari ini barang di toko diskon, lebih murah 50%.")],
    },
    "一个多月": {
        "noteId": "多 diletakkan setelah kata penggolong 个: 一个多月 = satu bulan lebih.",
        "examples": [ex("我在雅加达待了一个多月。", "Wǒ zài Yǎjiādá dāi le yí ge duō yuè.", "Saya tinggal di Jakarta selama lebih dari sebulan.")],
    },
    "40多天": {
        "noteId": "Angka bulat + 多 + 天 = empat puluhan hari (lebih dari 40 hari).",
        "examples": [ex("暑假一共有四十多天。", "Shǔjià yígòng yǒu sìshí duō tiān.", "Liburan musim panas totalnya lebih dari 40 hari.")],
    },
    "20多位": {
        "noteId": "Angka bulat + 多 + kata penggolong sopan 位 = lebih dari 20 orang (tamu).",
        "examples": [ex("今天来了二十多位客人。", "Jīntiān lái le èrshí duō wèi kèrén.", "Hari ini datang lebih dari 20 orang tamu.")],
    },
    "的情况下": {
        "noteId": "Pola 在……的情况下 = dalam keadaan / kondisi ….",
        "examples": [ex("在天气允许的情况下，我们去爬山。", "Zài tiānqì yǔnxǔ de qíngkuàng xià, wǒmen qù páshān.", "Dalam kondisi cuaca memungkinkan, kita pergi mendaki gunung.")],
    },
    "一个": {
        "noteId": "Perubahan nada: 个 bernada 4, sehingga 一 dibaca nada 2 → yí ge.",
        "examples": [ex("我有一个问题想请教您。", "Wǒ yǒu yí ge wèntí xiǎng qǐngjiào nín.", "Saya punya satu pertanyaan yang ingin ditanyakan kepada Anda.")],
    },
    "江北区": {
        "noteId": "Salah satu distrik pusat di Kota Chongqing (区 = distrik).",
        "examples": [ex("江北区有很多热闹的商圈。", "Jiāngběi Qū yǒu hěn duō rènao de shāngquān.", "Di Distrik Jiangbei ada banyak kawasan perbelanjaan yang ramai.")],
    },
}

# 总结页的重点句型（带印尼语释义 + 一条生活拼音例句）
SUMMARY_GRAMMAR_DETAIL = [
    {"pattern": "受……的影响", "gloss": "terdampak oleh …", "example": SENTENCE_GRAMMAR[0]["examples"][0]},
    {"pattern": "对于……来说", "gloss": "bagi … / menurut …", "example": SENTENCE_GRAMMAR[2]["examples"][0]},
    {"pattern": "首先……然后……最后", "gloss": "pertama … lalu … terakhir", "example": SENTENCE_GRAMMAR[5]["examples"][0]},
    {"pattern": "作为……", "gloss": "sebagai …", "example": SENTENCE_GRAMMAR[12]["examples"][0]},
    {"pattern": "太……了", "gloss": "sangat … sekali!", "example": SENTENCE_GRAMMAR[13]["examples"][0]},
    {"pattern": "在……的情况下才……", "gloss": "baru … setelah syarat terpenuhi", "example": SENTENCE_GRAMMAR[22]["examples"][0]},
]


def apply(data: dict) -> dict:
    for s in data["sentences"]:
        g = SENTENCE_GRAMMAR.get(s["i"])
        if g:
            s["grammar"] = g
    for w, extra in WORD_EXTRA.items():
        if w in data["dict"]:
            if extra.get("noteId"):
                data["dict"][w]["noteId"] = extra["noteId"]
            if extra.get("examples"):
                data["dict"][w]["examples"] = extra["examples"]
    from enrich_words import KEY, NOTE
    for w, (note, example) in NOTE.items():
        e = data["dict"].get(w)
        if e is None:
            continue
        e.setdefault("noteId", note)
        if example and not e.get("examples"):
            e["examples"] = [example]
    for w, (tip, colloc) in KEY.items():
        e = data["dict"].get(w)
        if e is None:
            continue
        e["tipId"] = tip
        e["colloc"] = [{"zh": a, "py": b, "id": c} for a, b, c in colloc]
    data["summary"]["grammarDetail"] = SUMMARY_GRAMMAR_DETAIL
    return data


def main():
    js = DATA_JS.read_text(encoding="utf-8")
    prefix = js[: js.index("{")]
    suffix = js[js.rindex("}") + 1:]
    data = json.loads(js[js.index("{"): js.rindex("}") + 1])
    apply(data)
    DATA_JS.write_text(prefix + json.dumps(data, ensure_ascii=False) + suffix, encoding="utf-8")
    with_ex = sum(1 for v in data["dict"].values() if v.get("examples"))
    with_nid = sum(1 for v in data["dict"].values() if v.get("noteId"))
    with_g = sum(1 for s in data["sentences"] if s.get("grammar") and s["grammar"].get("examples"))
    print(f"enriched: {with_g}/{len(data['sentences'])} 句带例句语法, {with_ex} 词带例句, {with_nid} 词带印尼语说明")
    import app
    app.main()


if __name__ == "__main__":
    main()
