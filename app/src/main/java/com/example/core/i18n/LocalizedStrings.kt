package com.example.core.i18n

import androidx.compose.runtime.staticCompositionLocalOf

data class AppStrings(
    val navHome: String = "Beranda",
    val navNodes: String = "Node",
    val navTrading: String = "Trading",
    val navSend: String = "Kirim",
    val navFeatures: String = "Fitur",
    val navAbout: String = "Tentang",
    val totalBalance: String = "Total Saldo",
    val xemUnitPrice: String = "Harga 1 XEM",
    val allCurrencies: String = "Semua Mata Uang",
    val send: String = "Kirim",
    val receive: String = "Terima",
    val sync: String = "Sinkron",
    val payout: String = "Payout",
    val trading: String = "Trading",
    val settings: String = "Pengaturan",
    val securityAudit: String = "Audit Keamanan",
    val language: String = "Bahasa",
    val currency: String = "Mata Uang",
    val quantumShield: String = "Perisai Kuantum",
    val addWallet: String = "Tambah Wallet",
    val screenShield: String = "Pelindung Layar (Anti-Screenshot)",
    val onChainActivity: String = "Aktivitas On-Chain",
    val spotTradingTitle: String = "Trading Spot API",
    val buy: String = "Beli",
    val sell: String = "Jual",
    val search: String = "Cari…",
    val aboutNem: String = "Tentang NEM (XEM)",
    val contactUs: String = "Hubungi Kami",
    val followDeviceLang: String = "Ikuti Bahasa HP (Otomatis)",
)

val LocalAppStrings = staticCompositionLocalOf { AppStrings() }

object LocalizedStrings {
    fun forLanguage(code: String): AppStrings = when (
        (if (code.isBlank() || code.equals("SYSTEM", ignoreCase = true)) WorldCatalog.resolveDeviceLanguageCode() else code).lowercase()
    ) {
        "id" -> AppStrings()
        "ms" -> AppStrings(
            navHome = "Utama", navNodes = "Nod", navTrading = "Dagang", navSend = "Hantar", navFeatures = "Ciri", navAbout = "Perihal",
            totalBalance = "Jumlah Baki", xemUnitPrice = "Harga 1 XEM", allCurrencies = "Semua Mata Wang",
            send = "Hantar", receive = "Terima", sync = "Segerak", payout = "Bayaran", trading = "Dagang",
            settings = "Tetapan", securityAudit = "Audit Keselamatan", language = "Bahasa", currency = "Mata Wang",
            quantumShield = "Perisai Kuantum", addWallet = "Tambah Dompet", screenShield = "Pelindung Skrin",
            onChainActivity = "Aktiviti On-Chain", spotTradingTitle = "Dagangan Spot API", buy = "Beli", sell = "Jual", search = "Cari…",
            aboutNem = "Tentang NEM (XEM)", contactUs = "Hubungi Kami", followDeviceLang = "Ikut Bahasa Telefon (Auto)",
        )
        "en" -> AppStrings(
            navHome = "Home", navNodes = "Nodes", navTrading = "Trade", navSend = "Send", navFeatures = "Tools", navAbout = "About",
            totalBalance = "Total Balance", xemUnitPrice = "1 XEM Price", allCurrencies = "All Currencies",
            send = "Send", receive = "Receive", sync = "Sync", payout = "Payout", trading = "Trading",
            settings = "Settings", securityAudit = "Security Audit", language = "Language", currency = "Currency",
            quantumShield = "Quantum Shield", addWallet = "Add Wallet", screenShield = "Screen Shield (Anti-Screenshot)",
            onChainActivity = "On-Chain Activity", spotTradingTitle = "Spot Trading API", buy = "Buy", sell = "Sell", search = "Search…",
            aboutNem = "About NEM (XEM)", contactUs = "Contact Us", followDeviceLang = "Follow Phone Language (Auto)",
        )
        "ar" -> AppStrings(
            navHome = "الرئيسية", navNodes = "العقد", navTrading = "تداول", navSend = "إرسال", navFeatures = "الأدوات",
            totalBalance = "إجمالي الرصيد", xemUnitPrice = "سعر 1 XEM", allCurrencies = "جميع العملات",
            send = "إرسال", receive = "استلام", sync = "مزامنة", payout = "المدفوعات", trading = "التداول",
            settings = "الإعدادات", securityAudit = "تدقيق الأمان", language = "اللغة", currency = "العملة",
            quantumShield = "درع كمي", addWallet = "إضافة محفظة", screenShield = "حماية الشاشة",
            onChainActivity = "نشاط السلسلة", spotTradingTitle = "تداول فوري API", buy = "شراء", sell = "بيع", search = "بحث…",
        )
        "zh" -> AppStrings(
            navHome = "首页", navNodes = "节点", navTrading = "交易", navSend = "转账", navFeatures = "功能",
            totalBalance = "总余额", xemUnitPrice = "1 XEM 价格", allCurrencies = "全部货币",
            send = "发送", receive = "接收", sync = "同步", payout = "收益", trading = "交易",
            settings = "设置", securityAudit = "安全审计", language = "语言", currency = "货币",
            quantumShield = "抗量子护盾", addWallet = "添加钱包", screenShield = "防截屏保护",
            onChainActivity = "链上活动", spotTradingTitle = "现货 API 交易", buy = "买入", sell = "卖出", search = "搜索…",
        )
        "zh-tw" -> AppStrings(
            navHome = "首頁", navNodes = "節點", navTrading = "交易", navSend = "轉帳", navFeatures = "功能",
            totalBalance = "總餘額", xemUnitPrice = "1 XEM 價格", allCurrencies = "全部貨幣",
            send = "發送", receive = "接收", sync = "同步", payout = "收益", trading = "交易",
            settings = "設定", securityAudit = "安全稽核", language = "語言", currency = "貨幣",
            quantumShield = "抗量子護盾", addWallet = "新增錢包", screenShield = "防截圖保護",
            onChainActivity = "鏈上活動", spotTradingTitle = "現貨 API 交易", buy = "買入", sell = "賣出", search = "搜尋…",
        )
        "ja" -> AppStrings(
            navHome = "ホーム", navNodes = "ノード", navTrading = "取引", navSend = "送金", navFeatures = "機能",
            totalBalance = "総残高", xemUnitPrice = "1 XEM 価格", allCurrencies = "全通貨",
            send = "送金", receive = "受取", sync = "同期", payout = "報酬", trading = "取引",
            settings = "設定", securityAudit = "セキュリティ診断", language = "言語", currency = "通貨",
            quantumShield = "耐量子シールド", addWallet = "ウォレット追加", screenShield = "スクショ防止",
            onChainActivity = "オンチェーン履歴", spotTradingTitle = "現物 API 取引", buy = "買い", sell = "売り", search = "検索…",
        )
        "ko" -> AppStrings(
            navHome = "홈", navNodes = "노드", navTrading = "거래", navSend = "전송", navFeatures = "도구",
            totalBalance = "총 잔액", xemUnitPrice = "1 XEM 가격", allCurrencies = "모든 통화",
            send = "보내기", receive = "받기", sync = "동기화", payout = "보상", trading = "거래",
            settings = "설정", securityAudit = "보안 감사", language = "언어", currency = "통화",
            quantumShield = "양자 보안", addWallet = "지갑 추가", screenShield = "화면 캡처 방지",
            onChainActivity = "온체인 활동", spotTradingTitle = "현물 API 거래", buy = "매수", sell = "매도", search = "검색…",
        )
        "es" -> AppStrings(
            navHome = "Inicio", navNodes = "Nodos", navTrading = "Trading", navSend = "Enviar", navFeatures = "Más",
            totalBalance = "Saldo Total", xemUnitPrice = "Precio 1 XEM", allCurrencies = "Todas las Monedas",
            send = "Enviar", receive = "Recibir", sync = "Sincr.", payout = "Pagos", trading = "Trading",
            settings = "Ajustes", securityAudit = "Auditoría", language = "Idioma", currency = "Moneda",
            quantumShield = "Escudo Cuántico", addWallet = "Añadir Wallet", screenShield = "Bloqueo de Capturas",
            onChainActivity = "Actividad On-Chain", spotTradingTitle = "Trading Spot API", buy = "Comprar", sell = "Vender", search = "Buscar…",
        )
        "fr" -> AppStrings(
            navHome = "Accueil", navNodes = "Nœuds", navTrading = "Trader", navSend = "Envoyer", navFeatures = "Outils",
            totalBalance = "Solde Total", xemUnitPrice = "Prix 1 XEM", allCurrencies = "Toutes Devises",
            send = "Envoyer", receive = "Recevoir", sync = "Synchro", payout = "Paiements", trading = "Trading",
            settings = "Paramètres", securityAudit = "Audit Sécurité", language = "Langue", currency = "Devise",
            quantumShield = "Bouclier Quantique", addWallet = "Ajouter Wallet", screenShield = "Anti-Capture",
            onChainActivity = "Activité On-Chain", spotTradingTitle = "Trading Spot API", buy = "Acheter", sell = "Vendre", search = "Chercher…",
        )
        "de" -> AppStrings(
            navHome = "Start", navNodes = "Nodes", navTrading = "Handel", navSend = "Senden", navFeatures = "Tools",
            totalBalance = "Gesamtguthaben", xemUnitPrice = "1 XEM Preis", allCurrencies = "Alle Währungen",
            send = "Senden", receive = "Empfangen", sync = "Sync", payout = "Auszahlung", trading = "Handel",
            settings = "Einstellungen", securityAudit = "Sicherheitsaudit", language = "Sprache", currency = "Währung",
            quantumShield = "Quantenschutz", addWallet = "Wallet hinzu", screenShield = "Screenshot-Schutz",
            onChainActivity = "On-Chain-Aktivität", spotTradingTitle = "Spot API Handel", buy = "Kaufen", sell = "Verkaufen", search = "Suchen…",
        )
        "pt", "pt-br" -> AppStrings(
            navHome = "Início", navNodes = "Nós", navTrading = "Trade", navSend = "Enviar", navFeatures = "Mais",
            totalBalance = "Saldo Total", xemUnitPrice = "Preço 1 XEM", allCurrencies = "Todas as Moedas",
            send = "Enviar", receive = "Receber", sync = "Sincr.", payout = "Pagamentos", trading = "Trading",
            settings = "Configurações", securityAudit = "Auditoria", language = "Idioma", currency = "Moeda",
            quantumShield = "Escudo Quântico", addWallet = "Add Carteira", screenShield = "Anti-Captura",
            onChainActivity = "Atividade On-Chain", spotTradingTitle = "Trading Spot API", buy = "Comprar", sell = "Vender", search = "Buscar…",
        )
        "ru" -> AppStrings(
            navHome = "Главная", navNodes = "Ноды", navTrading = "Трейдинг", navSend = "Перевод", navFeatures = "Опции",
            totalBalance = "Общий баланс", xemUnitPrice = "Цена 1 XEM", allCurrencies = "Все валюты",
            send = "Отправить", receive = "Получить", sync = "Синхр.", payout = "Выплаты", trading = "Торги",
            settings = "Настройки", securityAudit = "Аудит безопасности", language = "Язык", currency = "Валюта",
            quantumShield = "Квантовый щит", addWallet = "Кошелек", screenShield = "Защита экрана",
            onChainActivity = "Ончейн-активность", spotTradingTitle = "Спот API Торги", buy = "Купить", sell = "Продать", search = "Поиск…",
        )
        "hi" -> AppStrings(
            navHome = "होम", navNodes = "नोड्स", navTrading = "ट्रेड", navSend = "भेजें", navFeatures = "टूल",
            totalBalance = "कुल बैलेंस", xemUnitPrice = "1 XEM कीमत", allCurrencies = "सभी मुद्राएँ",
            send = "भेजें", receive = "प्राप्त", sync = "सिंक", payout = "भुगतान", trading = "ट्रेडिंग",
            settings = "सेटिंग्स", securityAudit = "सुरक्षा ऑडिट", language = "भाषा", currency = "मुद्रा",
            quantumShield = "क्वांटम शील्ड", addWallet = "वॉलेट जोड़ें", screenShield = "स्क्रीन सुरक्षा",
            onChainActivity = "ऑन-चेन गतिविधि", spotTradingTitle = "स्पॉट API ट्रेडिंग", buy = "खरीदें", sell = "बेचें", search = "खोजें…",
        )
        "th" -> AppStrings(
            navHome = "หน้าแรก", navNodes = "โหนด", navTrading = "เทรด", navSend = "โอน", navFeatures = "เครื่องมือ",
            totalBalance = "ยอดรวม", xemUnitPrice = "ราคา 1 XEM", allCurrencies = "ทุกสกุลเงิน",
            send = "ส่ง", receive = "รับ", sync = "ซิงค์", payout = "รางวัล", trading = "เทรด",
            settings = "ตั้งค่า", securityAudit = "ตรวจความปลอดภัย", language = "ภาษา", currency = "สกุลเงิน",
            quantumShield = "เกราะควอนตัม", addWallet = "เพิ่มกระเป๋า", screenShield = "กันจับภาพหน้าจอ",
            onChainActivity = "ธุรกรรม On-Chain", spotTradingTitle = "เทรด Spot API", buy = "ซื้อ", sell = "ขาย", search = "ค้นหา…",
        )
        "vi" -> AppStrings(
            navHome = "Trang chủ", navNodes = "Node", navTrading = "Giao dịch", navSend = "Gửi", navFeatures = "Tiện ích",
            totalBalance = "Tổng số dư", xemUnitPrice = "Giá 1 XEM", allCurrencies = "Tất cả tiền tệ",
            send = "Gửi", receive = "Nhận", sync = "Đồng bộ", payout = "Thưởng", trading = "Giao dịch",
            settings = "Cài đặt", securityAudit = "Kiểm tra bảo mật", language = "Ngôn ngữ", currency = "Tiền tệ",
            quantumShield = "Khiên lượng tử", addWallet = "Thêm ví", screenShield = "Chống chụp màn hình",
            onChainActivity = "Hoạt động On-Chain", spotTradingTitle = "Giao dịch Spot API", buy = "Mua", sell = "Bán", search = "Tìm…",
        )
        "tr" -> AppStrings(
            navHome = "Ana", navNodes = "Node", navTrading = "İşlem", navSend = "Gönder", navFeatures = "Araçlar",
            totalBalance = "Toplam Bakiye", xemUnitPrice = "1 XEM Fiyatı", allCurrencies = "Tüm Para Birimleri",
            send = "Gönder", receive = "Al", sync = "Eşitle", payout = "Ödeme", trading = "Trading",
            settings = "Ayarlar", securityAudit = "Güvenlik Denetimi", language = "Dil", currency = "Para Birimi",
            quantumShield = "Kuantum Kalkanı", addWallet = "Cüzdan Ekle", screenShield = "Ekran Koruması",
            onChainActivity = "On-Chain Hareket", spotTradingTitle = "Spot API İşlem", buy = "Al", sell = "Sat", search = "Ara…",
        )
        else -> AppStrings(
            navHome = "Home", navNodes = "Nodes", navTrading = "Trade", navSend = "Send/Receive", navFeatures = "Tools",
            totalBalance = "Total Balance", xemUnitPrice = "1 XEM Price", allCurrencies = "All Currencies",
            send = "Send", receive = "Receive", sync = "Sync", payout = "Payout", trading = "Trading",
            settings = "Settings", securityAudit = "Security Audit", language = "Language", currency = "Currency",
            quantumShield = "Quantum Shield", addWallet = "Add Wallet", screenShield = "Screen Shield (Anti-Screenshot)",
            onChainActivity = "On-Chain Activity", spotTradingTitle = "Spot Trading API", buy = "Buy", sell = "Sell", search = "Search…",
            aboutNem = "About NEM (XEM)", contactUs = "Contact Us", followDeviceLang = "Follow Phone Language (Auto)",
        )
    }
}
