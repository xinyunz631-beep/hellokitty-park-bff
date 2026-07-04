from pathlib import Path

import fitz
from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import mm
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.cidfonts import UnicodeCIDFont
from reportlab.platypus import (
    PageBreak,
    Paragraph,
    SimpleDocTemplate,
    Spacer,
    Table,
    TableStyle,
)


BASE_DIR = Path(__file__).resolve().parent
PDF_PATH = BASE_DIR / "HelloKitty乐园项目中期验收报告-2026-07-03.pdf"
RENDER_DIR = BASE_DIR / "rendered"

PINK = colors.HexColor("#f7dbe8")
PINK_LINE = colors.HexColor("#ff8cc4")
ACCENT = colors.HexColor("#c2185b")
TEXT = colors.HexColor("#0f172a")
MUTED = colors.HexColor("#64748b")
GRID = colors.HexColor("#d8dee8")


pdfmetrics.registerFont(UnicodeCIDFont("STSong-Light"))

styles = getSampleStyleSheet()
styles.add(
    ParagraphStyle(
        name="CJK",
        parent=styles["Normal"],
        fontName="STSong-Light",
        fontSize=9,
        leading=13,
        textColor=TEXT,
        wordWrap="CJK",
    )
)
styles.add(
    ParagraphStyle(
        name="TitleCJK",
        parent=styles["Title"],
        fontName="STSong-Light",
        fontSize=22,
        leading=28,
        textColor=TEXT,
        alignment=TA_CENTER,
        spaceAfter=6,
    )
)
styles.add(
    ParagraphStyle(
        name="SubtitleCJK",
        parent=styles["Normal"],
        fontName="STSong-Light",
        fontSize=11,
        leading=15,
        textColor=MUTED,
        alignment=TA_CENTER,
        spaceAfter=14,
    )
)
styles.add(
    ParagraphStyle(
        name="H1CJK",
        parent=styles["Heading1"],
        fontName="STSong-Light",
        fontSize=16,
        leading=21,
        textColor=TEXT,
        spaceBefore=4,
        spaceAfter=10,
    )
)
styles.add(
    ParagraphStyle(
        name="H2CJK",
        parent=styles["Heading2"],
        fontName="STSong-Light",
        fontSize=13,
        leading=18,
        textColor=TEXT,
        spaceBefore=6,
        spaceAfter=8,
    )
)
styles.add(
    ParagraphStyle(
        name="SmallCJK",
        parent=styles["Normal"],
        fontName="STSong-Light",
        fontSize=8,
        leading=11,
        textColor=TEXT,
        wordWrap="CJK",
    )
)
styles.add(
    ParagraphStyle(
        name="CardValue",
        parent=styles["Normal"],
        fontName="STSong-Light",
        fontSize=14,
        leading=18,
        textColor=ACCENT,
        alignment=TA_CENTER,
    )
)
styles.add(
    ParagraphStyle(
        name="CardLabel",
        parent=styles["Normal"],
        fontName="STSong-Light",
        fontSize=8,
        leading=10,
        textColor=MUTED,
        alignment=TA_CENTER,
    )
)


def p(text, style="CJK"):
    return Paragraph(text, styles[style])


def table(data, widths, font_size=8, header=True):
    body = [[p(str(cell), "SmallCJK") for cell in row] for row in data]
    t = Table(body, colWidths=widths, repeatRows=1 if header else 0)
    commands = [
        ("GRID", (0, 0), (-1, -1), 0.45, GRID),
        ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("LEFTPADDING", (0, 0), (-1, -1), 6),
        ("RIGHTPADDING", (0, 0), (-1, -1), 6),
        ("TOPPADDING", (0, 0), (-1, -1), 5),
        ("BOTTOMPADDING", (0, 0), (-1, -1), 5),
        ("FONTSIZE", (0, 0), (-1, -1), font_size),
    ]
    if header:
        commands.extend(
            [
                ("BACKGROUND", (0, 0), (-1, 0), PINK),
                ("TEXTCOLOR", (0, 0), (-1, 0), TEXT),
            ]
        )
    t.setStyle(TableStyle(commands))
    return t


def metric_cards(cards):
    row = []
    for value, label in cards:
        row.append([p(value, "CardValue"), Spacer(1, 2), p(label, "CardLabel")])
    card_tables = []
    for cell in row:
        inner = Table([[cell[0]], [cell[1]], [cell[2]]], colWidths=[91 * mm / 2])
        inner.setStyle(
            TableStyle(
                [
                    ("ALIGN", (0, 0), (-1, -1), "CENTER"),
                    ("VALIGN", (0, 0), (-1, -1), "MIDDLE"),
                    ("LEFTPADDING", (0, 0), (-1, -1), 4),
                    ("RIGHTPADDING", (0, 0), (-1, -1), 4),
                    ("TOPPADDING", (0, 0), (-1, -1), 3),
                    ("BOTTOMPADDING", (0, 0), (-1, -1), 3),
                ]
            )
        )
        card_tables.append(inner)
    t = Table([card_tables], colWidths=[(A4[0] - 36 * mm) / len(cards)] * len(cards))
    t.setStyle(
        TableStyle(
            [
                ("GRID", (0, 0), (-1, -1), 0.7, PINK_LINE),
                ("BACKGROUND", (0, 0), (-1, -1), colors.HexColor("#fff7fb")),
                ("VALIGN", (0, 0), (-1, -1), "MIDDLE"),
                ("TOPPADDING", (0, 0), (-1, -1), 7),
                ("BOTTOMPADDING", (0, 0), (-1, -1), 7),
            ]
        )
    )
    return t


def header_footer(canvas, doc):
    canvas.saveState()
    canvas.setFont("STSong-Light", 8)
    canvas.setFillColor(MUTED)
    canvas.drawString(18 * mm, 10 * mm, "HelloKitty 乐园项目中期验收报告")
    canvas.drawRightString(A4[0] - 18 * mm, 10 * mm, f"第 {doc.page} 页")
    canvas.restoreState()


def build_story():
    w = A4[0] - 36 * mm
    story = []

    story.append(Spacer(1, 18 * mm))
    story.append(p("HelloKitty 乐园项目中期验收报告", "TitleCJK"))
    story.append(p("后台管理地址、数据迁移校验、控制台功能与小程序功能汇总", "SubtitleCJK"))
    story.append(
        table(
            [
                ["报告日期", "2026-07-03"],
                [
                    "报告用途",
                    "用于项目第二期/中期验收材料归档，覆盖体验版小程序、后台控制台入口和会员资产数据迁移汇总。",
                ],
                ["后台控制台", "https://ty.hellokittypark.cn/admin；账号 admin；密码由项目负责人通过线下安全渠道提供。"],
                [
                    "数据范围",
                    "生产库当前会员资产汇总；K 币/卡币按迁移账户清单的卡币账户单独统计，活动币单独列示，成长值/积分按会员资产口径统计。",
                ],
                [
                    "核验方式",
                    "只读查询生产 PostgreSQL；只读统计迁移账户清单；匿名检查公网后台与 BFF 健康接口。",
                ],
            ],
            [28 * mm, w - 28 * mm],
        )
    )
    story.append(Spacer(1, 7 * mm))
    story.append(p("结论摘要", "H2CJK"))
    story.append(
        p(
            "截至报告生成时，生产域名后台入口、后台配置服务和小程序 BFF 服务均可访问；会员迁移资产已形成会员档案、老会员绑定、K 币/卡币账户、活动币账户、成长值/积分、券资产、POS/老 CRM 兼容资产查询与核销能力。小程序已重点接入七鱼客服、出票失败自动退款与创蓝短信、银行合作券兑换码、小程序兑换和 POS 会员资产兼容链路。"
        )
    )
    story.append(PageBreak())

    story.append(p("1. 交付入口与健康状态", "H1CJK"))
    story.append(
        table(
            [
                ["项目", "地址/账号", "核验结果"],
                [
                    "后台控制台入口",
                    "https://ty.hellokittypark.cn/admin<br/>账号：admin<br/>密码：由项目负责人通过线下安全渠道提供",
                    "2026-07-03 14:04 CST 匿名 HEAD 返回 301 到 /admin/；/admin/login 返回 200 OK。",
                ],
                [
                    "后台管理接口",
                    "https://ty.hellokittypark.cn/api/admin-config/status",
                    "返回 success=true，module=hellokitty-park-admin-config-service，status=UP。",
                ],
                [
                    "小程序 BFF 健康接口",
                    "https://ty.hellokittypark.cn/bff/actuator/health",
                    "返回 status=UP。",
                ],
                [
                    "体验版小程序",
                    "AppID: wx72b9e08ce45d3e79",
                    "用于微信开发者工具/体验版发布核验；小程序业务接口统一走 BFF 登录态。",
                ],
            ],
            [32 * mm, 67 * mm, w - 99 * mm],
        )
    )
    story.append(Spacer(1, 3 * mm))
    story.append(p("说明：后台控制台入口按本次验收指定生产域名填写；账号口令仅用于本验收材料交付。"))
    story.append(Spacer(1, 7 * mm))
    story.append(p("2. 数据迁移校验汇总", "H1CJK"))
    story.append(p("2.1 迁移源数据口径汇总", "H2CJK"))
    story.append(
        table(
            [
                ["数据口径", "对象规模", "关键汇总"],
                [
                    "会员基础数据",
                    "会员记录 491,352 行；会员编号唯一 491,352；手机号去重 155,601。",
                    "迁移前积分余额合计 18,605,794.54；注册时间范围 2019-11-25 至 2026-06-17；等级以初级会员为主。",
                ],
                [
                    "账户资产数据",
                    "账户记录 190,471 行；关联会员去重 186,801。",
                    "总实际余额 4,850,866.23；总可用余额 4,850,866.23；有效账户 190,459，冻结 12。",
                ],
                [
                    "K 币/卡币账户",
                    "卡币账户 1,470 条；关联会员 802。",
                    "实际余额 1,271.23；可用余额 1,271.23；有余额账户 276 个。",
                ],
                [
                    "活动币账户",
                    "活动币账户 189,001 条；关联会员 186,667。",
                    "实际余额 4,849,595.00；可用余额 4,849,595.00；有余额账户 121,678 个。",
                ],
            ],
            [31 * mm, 61 * mm, w - 92 * mm],
        )
    )
    story.append(Spacer(1, 3 * mm))
    story.append(p("源数据仅用于迁移口径校验；验收汇总以当前生产库与账户清单按账户类型重新统计结果为准。"))
    story.append(PageBreak())

    story.append(p("2.2 当前会员资产汇总", "H1CJK"))
    story.append(
        metric_cards(
            [
                ("490,133", "有效会员档案"),
                ("1,271.23", "K 币/卡币可用"),
                ("4,849,595.00", "活动币可用"),
                ("18,875,707", "成长值/积分"),
                ("155,509", "老会员绑定"),
            ]
        )
    )
    story.append(Spacer(1, 5 * mm))
    story.append(
        table(
            [
                ["资产项", "当前汇总", "说明"],
                ["会员状态", "ENABLED 490,132；DISABLED 1。", "有效会员口径来自生产库会员档案。"],
                ["会员等级", "L1 490,013；L2 64；L3 56。", "等级编码对应管理端会员等级配置。"],
                [
                    "K 币/卡币余额",
                    "卡币账户 1,470 条；关联会员 802；实际余额 1,271.23；可用余额 1,271.23；有余额账户 276 个。",
                    "按账户类型=卡币账户统计，作为本报告 K 币余额口径。",
                ],
                [
                    "活动币余额",
                    "活动币账户 189,001 条；关联会员 186,667；实际余额 4,849,595.00；可用余额 4,849,595.00；有余额账户 121,678 个；冻结账户 12。",
                    "活动币与 K 币/卡币分开列示，不计入 K 币余额卡片。",
                ],
                [
                    "账户总量校验",
                    "账户总记录 190,471；关联会员去重 186,801；总实际/可用余额 4,850,866.23。",
                    "仅用于账户清单总额勾稽，不作为 K 币单项余额展示。",
                ],
                [
                    "成长值/积分",
                    "会员档案成长值/积分合计 18,875,707；成长流水 119,849 条，流水成长值 18,639,501。",
                    "当前业务口径为成长值=积分，可在会员档案和流水表查询。",
                ],
                [
                    "历史消费汇总",
                    "order_count 134,877；paid_amount_cent 5,977,669,005 分，即 59,776,690.05 元。",
                    "用于老会员历史消费资产回显。",
                ],
                [
                    "券资产",
                    "CRM 券实例 40，可用 38、已用 1；Promotion 同源券 70，可用 47、已用 5、失效 15。",
                    "覆盖后台发券、小程序领券/K 币兑换、银行合作券兑换码和下单用券同源资产。",
                ],
                [
                    "POS/老 CRM 兼容",
                    "老会员绑定 155,509；老会员导入标识 490,109。",
                    "POS 和老 CRM 会员接口无缝兼容，可查询会员资产、核销券、K 币/卡币、活动币和会员餐饮折扣。",
                ],
                [
                    "会员中心资产配置",
                    "资产入口 22 个，启用 19 个；兑换类入口 9 个；消耗 K 币/积分入口 11 个。",
                    "对应小程序会员中心服务入口和兑换专区。",
                ],
            ],
            [30 * mm, 69 * mm, w - 99 * mm],
            font_size=7,
        )
    )
    story.append(Spacer(1, 3 * mm))
    story.append(
        p(
            "数据库只读查询时间：2026-07-03 13:27:08 CST；账户清单按类型重新统计时间：2026-07-03 14:15:08 CST。本节只输出汇总，不包含手机号、证件号、OpenID、券号等个人或业务敏感明细。",
            "SmallCJK",
        )
    )
    story.append(PageBreak())

    story.append(p("3. 后台管理控制台功能汇总", "H1CJK"))
    story.append(
        p(
            "后台管理端采用工作台、商品交易、游客增长、内容体验、现场运营、系统管理等一级域组织，已具备登录鉴权、权限菜单、真实接口请求、统一导出和各业务中心配置能力。"
        )
    )
    story.append(Spacer(1, 4 * mm))
    story.append(
        table(
            [
                ["功能域", "已覆盖能力"],
                [
                    "工作台",
                    "实时经营总览，覆盖今日订单、支付金额、待入园、待入住、待发货、售后待审、渠道订单、业态收入和热玩项目。",
                ],
                [
                    "票务中心",
                    "门票商品、价格库存、票种规则、售卖渠道、发布审核、票码管理、年卡激活和核销记录；出票失败可自动退款并发送创蓝短信通知。",
                ],
                [
                    "订单中心",
                    "订单工作台、订单查询、订单详情、时间线、售后履约、物流处理、评价审核、财务对账、风险处理和订单导出任务。",
                ],
                ["在线商城", "商品管理、分类货架、商品新增/编辑、促销赠品、商品上架状态和商城真实接口。"],
                ["酒店中心", "酒店资料、房型套餐、房态价量、入住规则、房态日志和酒店可售配置。"],
                [
                    "会员管理",
                    "会员档案、会员补录、会员码核销、收货地址、会员批量导入、资产批量调账、会员变更记录、会员等级、成长值/积分、会员权益和会员中心资产。",
                ],
                [
                    "活动与优惠券",
                    "活动列表、新人注册礼、免费领券、促销折扣、券模板库、券包库、券包实例、发券批次、会员券实例、券码管理、三方券库存、定向发券、预算核销和互斥规则；银行合作券支持批量生成兑换码并对接小程序兑换。",
                ],
                [
                    "POS 与老 CRM 兼容",
                    "保留老 CRM 会员接口兼容层，POS 可直接查询会员资产、核销券、查询 K 币/卡币与活动币，并识别会员餐饮折扣。",
                ],
                ["内容体验", "小程序首页运营位、广告位、内容配置、素材资产、活动落地页、导览和富文本内容。"],
                ["系统管理", "权限角色、账号、权限点、审计日志、字典、通知、消息模板、渠道集成、设备和统一下载中心。"],
            ],
            [34 * mm, w - 34 * mm],
            font_size=7,
        )
    )
    story.append(Spacer(1, 3 * mm))
    story.append(
        p(
            "阶段验收记录显示，管理后台关键路由已通过类型检查、路由检查、构建和浏览器抽验；真实硬件、真实支付、出票核销和退款短信等链路需结合业务样本持续留档。",
            "SmallCJK",
        )
    )
    story.append(PageBreak())

    story.append(p("4. 小程序功能汇报", "H1CJK"))
    story.append(
        p(
            "小程序主包包含首页、乐园、我的三个主入口，并按商城、会员、酒店、票务、餐饮和订单拆分分包。当前实现以真实 BFF 接口为主，运行态 mock 已收口，支付等高风险链路不再模拟成功。"
        )
    )
    story.append(Spacer(1, 4 * mm))
    story.append(
        table(
            [
                ["重点功能", "已覆盖能力"],
                ["首页与内容", "首页 banner、八宫格入口、节目单、热门项目、吃喝玩乐、广告位聚合、客服入口和内容运营位。"],
                [
                    "七鱼客服对接",
                    "已接入网易七鱼客服；客服会话可带入/查询会员信息，用于客服识别会员身份、资产与服务上下文。",
                ],
                [
                    "乐园与票务",
                    "门票预定、商品日历、票种规则、价格库存、活动列表/详情、园区项目列表/详情、导览、票务确认单和支付后订单详情轮询；出票失败自动退款并触发创蓝短信通知。",
                ],
                [
                    "会员中心",
                    "会员首页、会员资料、会员码、老会员绑定、会员卡/年卡、我的券、券详情、领券中心、成长值/积分、K 币/卡币余额、活动币资产、流水/兑换、会员权益和客服。",
                ],
                [
                    "银行合作券兑换",
                    "后台可批量生成银行合作券兑换码；小程序券码兑换入口已对接，兑换后进入会员券资产并可在用券链路读取。",
                ],
                [
                    "POS/老 CRM 兼容",
                    "小程序和 POS 共享会员资产口径；POS 可通过兼容老 CRM 接口查询会员资产、核销券、K 币/卡币、活动币和会员餐饮折扣。",
                ],
                ["在线商城", "商城首页、分类、搜索、商品列表、推荐商品、商品详情、购物车、收藏、赠品选择、统一确认单和可用券选择。"],
                ["酒店与订单", "酒店首页、房型详情、酒店确认单、入住人/日期选择、订单列表、订单详情、地址管理、取消订单、售后申请、售后进度、物流和评价。"],
                ["技术与安全", "登录态、刷新令牌、手机号授权、HMAC 签名写接口、真实微信支付失败阻断、统一错误/空态处理。"],
            ],
            [34 * mm, w - 34 * mm],
            font_size=7,
        )
    )
    story.append(Spacer(1, 3 * mm))
    story.append(
        p(
            "小程序 AppID：wx72b9e08ce45d3e79。体验版发布、微信支付成功、真实出票核销和真实退款返还属于需要微信开发者工具、支付权限和真实业务样本配合的验收项。",
            "SmallCJK",
        )
    )
    story.append(PageBreak())

    story.append(p("5. 验收结论与建议", "H1CJK"))
    story.append(
        table(
            [
                ["项目", "结论"],
                ["后台控制台", "生产域名后台入口已可访问；控制台地址 https://ty.hellokittypark.cn/admin，账号 admin，密码由项目负责人通过线下安全渠道提供。"],
                [
                    "数据迁移",
                    "会员基础数据和账户资产数据已完成汇总；K 币/卡币余额按账户类型=卡币账户单独列示，活动币单独汇总，成长值/积分按会员资产口径单独列示。",
                ],
                [
                    "后台控制台功能",
                    "已覆盖会员、票务、订单、营销、内容、商城、酒店、POS/老 CRM 兼容、系统管理和数据看板等中期验收功能面。",
                ],
                [
                    "小程序重点能力",
                    "已覆盖首页、乐园、会员、商城、酒店、票务、订单入口，并重点完成七鱼客服会员信息查询、出票失败自动退款+创蓝短信、银行合作券兑换码、小程序兑换和 POS 资产兼容。",
                ],
                ["交付建议", "本报告可作为中期验收材料；真实支付/出票/硬件联调结果建议作为单独附件或后续专项验收记录补充。"],
            ],
            [36 * mm, w - 36 * mm],
        )
    )
    story.append(Spacer(1, 5 * mm))
    story.append(p("本报告不包含代码变更、数据库写入或部署发布。"))
    story.append(Spacer(1, 4 * mm))
    story.append(p("资料来源："))
    sources = [
        "1. 生产 PostgreSQL 只读汇总，数据库 hellokitty_park，查询时间 2026-07-03 13:27:08 CST。",
        "2. 迁移会员基础数据与账户资产数据只读统计，账户资产按账户类型拆分 K 币/卡币与活动币。",
        "3. 后台管理端本地资料：hkp-admin 管理端路由与阶段验收文档。",
        "4. 小程序本地资料：hkp-mp app.config.ts、当前状态文档和页面注册表。",
        "5. 公网入口匿名健康检查，检查时间 2026-07-03 14:04 CST。",
    ]
    for source in sources:
        story.append(p(source, "SmallCJK"))
        story.append(Spacer(1, 1.2 * mm))
    return story


def render_pdf():
    RENDER_DIR.mkdir(exist_ok=True)
    for old in RENDER_DIR.glob("page-*.png"):
        old.unlink()
    doc = fitz.open(PDF_PATH)
    for idx, page in enumerate(doc, 1):
        pix = page.get_pixmap(matrix=fitz.Matrix(2, 2), alpha=False)
        pix.save(RENDER_DIR / f"page-{idx}.png")
    doc.close()


def main():
    doc = SimpleDocTemplate(
        str(PDF_PATH),
        pagesize=A4,
        rightMargin=18 * mm,
        leftMargin=18 * mm,
        topMargin=18 * mm,
        bottomMargin=18 * mm,
        title="HelloKitty 乐园项目中期验收报告",
        author="HelloKitty Park",
    )
    doc.build(build_story(), onFirstPage=header_footer, onLaterPages=header_footer)
    render_pdf()
    print(PDF_PATH)


if __name__ == "__main__":
    main()
