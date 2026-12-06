package com.bluetooth.carremote.data

import java.util.Locale

/**
 * 轻量多语言字典：所有界面文案统一在此维护，`text(key, language)` 按语言返回。
 * 术语约定：Bluetooth / Serial / Remote / Settings / Scan / Disconnect 等保持全应用一致。
 */
object L10n {

    private val zh = mapOf(
        // 导航与标题
        "home" to "主页", "bluetooth" to "蓝牙", "debug" to "调试", "remote" to "遥控",
        "settings" to "设置", "help" to "帮助", "wave" to "波形",
        "title_home" to "蓝牙遥控助手", "title_devices" to "蓝牙连接",
        "title_debug" to "串口调试", "title_remote" to "遥控器", "title_settings" to "设置",
        "title_help" to "帮助 · 图标说明",

        // 连接状态
        "state_connected" to "已连接", "state_connecting" to "连接中…",
        "state_failed" to "连接失败", "state_disconnected" to "未连接", "state_server" to "SPP 服务端",

        // 通用按钮
        "btn_scan" to "扫描", "btn_stop" to "停止", "btn_disconnect" to "断开",
        "btn_server" to "服务端", "btn_stop_server" to "停止服务端", "btn_connect" to "直连",
        "btn_save" to "保存", "btn_cancel" to "取消", "btn_ok" to "确定", "btn_close" to "关闭",
        "btn_delete" to "删除", "btn_edit" to "编辑", "btn_rename" to "重命名", "btn_add" to "添加",
        "btn_import" to "导入", "btn_export" to "导出", "btn_manage" to "管理", "btn_done" to "完成",
        "btn_select_all" to "全选", "btn_deselect_all" to "取消全选", "btn_enable" to "开启",
        "btn_start" to "开始", "btn_collapse" to "收起",

        // 设备页
        "devices_current" to "当前连接", "devices_manual" to "手动直连",
        "devices_manual_hint" to "输入 MAC，如 3C:26:BE:AF:C1:D2",
        "devices_search" to "搜索设备名 / MAC / 别名", "devices_list" to "设备列表",
        "devices_scanning" to "正在扫描附近设备…", "devices_idle" to "点击右上角扫描开始搜索",
        "devices_bt_off" to "蓝牙未开启，点击右侧按钮开启", "devices_bonded" to "已配对",
        "devices_alias_title" to "设备别名", "devices_alias_label" to "备注名称",
        "devices_mac_invalid" to "MAC 格式不正确，形如 3C:26:BE:AF:C1:D2",
        "devices_bt_off_connect" to "请先开启蓝牙", "devices_bt_unsupported" to "设备不支持蓝牙",
        "devices_perm_denied" to "未授予扫描权限，无法扫描设备",
        "set_uuid_invalid" to "UUID 格式无效：请填写 4 位十六进制（如 FFE0）或完整 UUID",
        "type_classic" to "经典", "type_unknown" to "未知",

        // 调试页
        "debug_logs" to "收发日志", "debug_search_logs" to "搜索日志",
        "debug_quick" to "快捷指令", "debug_add_cmd" to "添加指令",
        "debug_empty" to "暂无收发数据", "debug_empty_hint" to "连接设备后，收发内容会按时间显示在这里",
        "debug_empty_filter" to "该分类暂无数据",
        "debug_copy_all" to "复制全部日志", "debug_share" to "分享日志", "debug_clear" to "清空日志",
        "debug_save" to "保存日志", "debug_wave" to "波形显示", "debug_send_file" to "发送文件",
        "debug_input_placeholder" to "输入指令，如 AT+NAME?",
        "debug_input_placeholder_hex" to "十六进制，如 41 54 0D 0A",
        "debug_hex_send" to "HEX 发送", "debug_newline" to "换行", "debug_loop" to "循环",
        "debug_loop_off" to "循环 关", "debug_custom_loop" to "自定义循环", "debug_script" to "脚本",
        "debug_crc" to "CRC", "debug_history" to "发送历史", "debug_no_history" to "暂无发送历史",
        "debug_latest" to "最新", "debug_copied" to "已复制", "debug_all_copied" to "全部日志已复制",
        "debug_no_content" to "暂无可复制内容", "debug_no_log_save" to "暂无日志可保存",
        "debug_no_log_share" to "暂无日志可分享", "debug_share_subject" to "蓝牙串口调试日志",
        "debug_share_chooser" to "分享调试日志", "debug_save_chooser" to "保存 / 分享日志文件",
        "debug_file_read_fail" to "读取文件失败：", "debug_hex_invalid" to "十六进制格式无效",
        "debug_send_fail" to "发送失败：设备未连接", "debug_script_title" to "批量脚本发送",
        "debug_script_hint" to "每行一条指令，依次发送", "debug_script_interval" to "行间隔（毫秒）",
        "debug_script_exec" to "执行", "debug_quick_add_hint" to "如 AT+BAUD=9600",
        "debug_quick_empty" to "暂无快捷指令，添加后可在调试页一键发送",
        "debug_quick_reset" to "恢复默认", "debug_custom_loop_title" to "自定义循环发送",
        "debug_interval_ms" to "间隔（毫秒）", "debug_times" to "次数（0=无限）",
        "debug_file_send_note" to "文件 %d 字节",
        "filter_all" to "全部", "filter_tx" to "发送", "filter_rx" to "接收", "filter_sys" to "系统",
        "debug_loop_close" to "关闭循环发送", "debug_every" to "每 %s 发送一次",

        // 设置页
        "set_bt_module" to "蓝牙模块", "set_module_type" to "模块类型",
        "set_mtu" to "BLE MTU", "set_mtu_default" to "默认（20 字节分包）",
        "set_custom_uuid" to "自定义 UUID", "set_service_uuid" to "服务 UUID", "set_not_set" to "未设置",
        "set_comm" to "通讯", "set_newline" to "换行符", "set_encoding" to "中文编码",
        "set_loop" to "循环发送", "set_unlimited" to "无限", "set_auto_reconnect" to "自动重连",
        "set_hex_display" to "十六进制显示", "set_general" to "通用", "set_language" to "界面语言",
        "set_follow_system" to "跟随系统", "set_keepalive" to "后台保活通知",
        "set_update" to "更新", "set_check_update" to "检查更新", "set_checking" to "检查中…",
        "set_auto_update" to "自动更新",
        "set_auto_update_hint" to "GitHub 发布新版本且含 APK 时，自动下载并提示安装。",
        "set_help" to "帮助", "set_icons" to "图标说明",
        "set_info" to "说明", "set_author" to "作者", "set_copy" to "复制",
        "set_macros_title" to "录制的宏（在遥控器画布中作为宏按钮使用）",
        "set_no_macro" to "暂无宏，在遥控页使用“宏录制”生成后会自动作为宏按钮添加到当前配置。",
        "set_choose_module" to "选择模块类型", "set_choose_newline" to "选择换行符",
        "set_choose_encoding" to "选择中文编码（收发需与模块一致）",
        "set_rename_macro" to "重命名宏", "set_edit_macro" to "编辑宏步骤：",
        "set_add_step" to "+ 添加步骤", "set_delay_ms" to "延时 ms", "set_cmd" to "指令",
        "set_new_version" to "发现新版本", "set_commit" to "提交",
        "set_no_apk" to "最新 Release 暂无 APK，可前往仓库查看。",
        "set_download_install" to "下载安装", "set_repo" to "仓库",
        "set_latest" to "已是最新版本", "set_check_fail" to "检查更新失败：",
        "set_network_error" to "网络异常，请检查网络连接后重试", "set_download_fail" to "下载失败：",
        "set_install_permission" to "未开启「安装未知应用」权限，请在系统设置中允许后重试",
        "set_about" to "支持经典 SPP(HC-05/06) 与多种 BLE 模块自动适配",
        "set_loop_defaults" to "默认循环发送参数", "set_mtu_title" to "BLE MTU（空 = 不协商）",
        "set_mtu_range" to "范围 23–512，协商成功后按 MTU-3 分包。",
        "set_uuid_title" to "自定义 BLE UUID", "set_uuid_enable" to "启用自定义 UUID",
        "set_uuid_write" to "Write UUID", "set_uuid_notify" to "Notify UUID（可空）",
        "set_language_title" to "界面语言",

        // 遥控页
        "remote_vertical" to "竖屏模式", "remote_vertical_desc" to "默认竖屏，进入后隐藏导航栏",
        "remote_landscape" to "横屏模式", "remote_landscape_desc" to "进入后自动横屏，隐藏导航栏（沉浸式）",
        "remote_custom_v" to "自定义竖屏", "remote_custom_h" to "自定义横屏",
        "remote_new_v" to "自定义 +", "remote_new_v_desc" to "新建竖屏遥控配置",
        "remote_new_h" to "自定义 +", "remote_new_h_desc" to "新建横屏遥控配置",
        "remote_components" to "个组件", "remote_record" to "宏录制", "remote_stop_record" to "停止录制",
        "remote_steps" to "步", "remote_manage" to "管理", "remote_export" to "导出配置",
        "remote_export_all" to "未选择时导出全部", "remote_import" to "导入配置",
        "remote_rename_cfg" to "重命名配置", "remote_delete_cfg" to "删除配置",
        "remote_delete_confirm" to "确定删除选中的", "remote_delete_confirm2" to "套配置？此操作不可撤销。",
        "remote_deleted" to "已删除", "remote_import_title" to "导入遥控配置",
        "remote_import_preview" to "检测到", "remote_import_preview2" to "套配置，导入后将追加到列表",
        "remote_import_empty" to "已读取剪贴板；若无内容，请粘贴之前导出的配置 JSON",
        "remote_imported" to "已导入", "remote_import_fail" to "导入失败",
        "remote_exported" to "已复制 %d 套配置为 JSON", "remote_imported_toast" to "已导入 %d 套配置",
        "remote_deleted_toast" to "已删除 %d 套配置",
        "remote_save_macro" to "保存宏", "remote_macro_name" to "宏名称",
        "remote_macro_hint" to "将自动作为宏按钮添加到当前配置", "remote_save" to "保存",
        "remote_not_save" to "不保存", "remote_choose_op" to "选择要执行的操作",
        "macro_word" to "宏",
        "remote_components_drawer" to "组件", "remote_add_component" to "添加组件",
        "remote_existing" to "已有组件", "remote_editor_hint" to "组件可拖拽移动，轻触组件可配置",
        "remote_add_component_title" to "添加组件",

        // 控件画布
        "cmp_button" to "按钮", "cmp_toggle" to "开关", "cmp_joystick" to "摇杆（360°）",
        "cmp_slider_h" to "拖动条（横向，递增 0→100）", "cmp_slider_v" to "拖动条（竖向，递增 0→100）",
        "cmp_spring_h" to "横向回中摇杆（-100 ↔ 100）", "cmp_spring_v" to "竖向回中摇杆（-100 ↔ 100）",
        "cmp_macro" to "宏按钮", "cmp_trigger_pair" to "扳机合成轴（-100 ↔ 100）",
        "cmp_on" to "开", "cmp_off" to "关", "cmp_config" to "配置",
        "cmp_bind_macro" to "绑定宏（点击下方宏即执行其录制的所有步骤）",
        "cmp_no_macro" to "暂无宏，请先在遥控页录制。", "cmp_unbind" to "取消绑定",
        "cmp_label" to "显示名称", "cmp_cmd_template" to "指令模板",
        "cmp_long_cmd" to "长按指令（可留空）", "cmp_toggle_off_cmd" to "关闭指令（toggle 关闭时发送）",
        "cmp_size" to "组件尺寸（= 触摸触发区域 = 视觉显示大小）：", "cmp_dp" to "dp",

        // 帮助页
        "help_general" to "通用 / 顶部栏", "help_nav" to "底部导航 / 主页",
        "help_devices" to "蓝牙页", "help_debug" to "串口调试页", "help_remote" to "遥控器页",
        "help_settings" to "设置页", "help_faq" to "FAQ / 排错",

        // 波形页
        "wave_title" to "实时波形", "wave_points" to "点", "wave_hint" to "自动解析接收数据中的数值，最多 4 通道；无数值的行会忽略。",

        // 首页
        "home_features" to "功能", "home_system" to "系统",
        "home_remote_desc" to "8 类自定义控件，可配置指令与宏录制",
        "home_debug_desc" to "AT 指令收发，日志查看，快捷命令",
        "home_bt_desc" to "扫描并连接各类经典 / BLE 蓝牙模块",
        "home_macros" to "已录制的宏（点击执行）",

        // 单位
        "unit_bytes" to "字节", "unit_times" to "次", "unit_profiles" to "套",

        // 无障碍描述
        "cd_favorite" to "收藏", "cd_unfavorite" to "取消收藏", "cd_alias" to "设置别名",
        "cd_settings" to "设置", "cd_resume" to "继续", "cd_pause" to "暂停", "cd_clear" to "清空",
        "cd_edit_steps" to "编辑宏步骤", "cd_send" to "发送", "cd_add" to "添加", "cd_delete" to "删除",
        "cd_more" to "更多", "cd_history" to "发送历史", "cd_pause_scroll" to "暂停自动滚动",
        "cd_resume_scroll" to "恢复自动滚动", "cd_save_log" to "保存日志", "cd_wave" to "波形显示",
        "cd_send_file" to "发送文件",

        // 帮助条目
        "h1n" to "齿轮", "h1d" to "设置入口；主页、调试页、遥控器页右上角均有",
        "h2n" to "返回箭头", "h2d" to "返回上一页或退出当前遥控配置",
        "h3n" to "›", "h3d" to "可点击进入下一级页面",
        "h4n" to "● 绿 / 黄 / 红 / 灰", "h4d" to "连接状态：已连接 / 连接中 / 连接失败 / 未连接，点击可进入蓝牙页",
        "h5n" to "房子", "h5d" to "主页",
        "h6n" to "蓝牙", "h6d" to "蓝牙连接页",
        "h7n" to "终端", "h7d" to "串口调试页",
        "h8n" to "手柄", "h8d" to "遥控器页",
        "h9n" to "▶", "h9d" to "已录制的宏，点击立即执行",
        "h10n" to "蓝牙", "h10d" to "进入蓝牙连接页或表示蓝牙未开启",
        "h11n" to "雷达", "h11d" to "正在扫描附近设备",
        "h12n" to "刷新", "h12d" to "重新扫描设备",
        "h13n" to "放大镜", "h13d" to "按设备名 / MAC / 别名搜索",
        "h14n" to "星标", "h14d" to "收藏 / 取消收藏设备，收藏设备优先显示",
        "h15n" to "空心星", "h15d" to "未收藏设备",
        "h16n" to "铅笔", "h16d" to "设置设备别名（长按星标旁按钮）",
        "h17n" to "S", "h17d" to "本机作为 SPP 服务端等待客户端连入",
        "h18n" to "×", "h18d" to "断开当前连接",
        "h19n" to "↓", "h19d" to "自动滚动 / 跳到最新日志",
        "h20n" to "⋮", "h20d" to "更多操作（复制全部、分享、清空日志）",
        "h21n" to "复制", "h21d" to "复制全部日志",
        "h22n" to "分享", "h22d" to "分享调试日志",
        "h23n" to "垃圾桶", "h23d" to "清空日志",
        "h24n" to "+", "h24d" to "添加快捷指令",
        "h25n" to "发送", "h25d" to "发送输入框内容",
        "h26n" to "时钟", "h26d" to "历史命令",
        "h27n" to "HEX", "h27d" to "十六进制显示/发送；把文字按当前中文编码转换为字节显示",
        "h28n" to "放大镜", "h28d" to "按关键词过滤日志",
        "h29n" to "保存", "h29d" to "把日志保存为 txt 并分享",
        "h30n" to "图表", "h30d" to "实时波形：解析接收数值并绘制多通道曲线",
        "h31n" to "回形针", "h31d" to "读取本地文件并按原始字节发送",
        "h32n" to "↻", "h32d" to "设置间隔与次数后重复发送输入内容",
        "h33n" to "≡", "h33d" to "每行一条指令，按顺序间隔发送",
        "h34n" to "#", "h34d" to "计算输入框内容的 CRC32 并追加",
        "h35n" to "手柄", "h35d" to "遥控配置",
        "h36n" to "铅笔", "h36d" to "编辑配置或编辑布局",
        "h37n" to "+", "h37d" to "新增配置或添加组件",
        "h38n" to "返回箭头", "h38d" to "退出遥控/编辑页",
        "h39n" to "红点", "h39d" to "宏录制中，旁边数字为已录制步数",
        "h40n" to "三横线", "h40d" to "打开组件列表菜单",
        "h41n" to "垃圾桶", "h41d" to "删除组件",
        "h42n" to "导出配置", "h42d" to "复制全部遥控配置为 JSON",
        "h43n" to "导入配置", "h43d" to "从剪贴板粘贴配置 JSON",
        "h44n" to "管理 / 完成", "h44d" to "进入或退出批量管理模式",
        "h45n" to "全选 / 勾选框", "h45d" to "管理中全选或逐个选择配置，确认后可批量删除",
        "h46n" to "铅笔", "h46d" to "重命名宏",
        "h47n" to "三横线", "h47d" to "编辑宏步骤的延时与指令",
        "h48n" to "垃圾桶", "h48d" to "删除宏",
        "h49n" to "M", "h49d" to "BLE MTU 协商字节数",
        "h50n" to "U", "h50d" to "自定义 BLE 服务与特征 UUID",
        "h51n" to "语言", "h51d" to "界面语言：跟随系统 / 中文 / English",
        "h52n" to "通知", "h52d" to "后台保活通知，降低连接被回收概率",
        "h53n" to "?", "h53d" to "确认模块已上电并处于可发现模式；Android 11 以下需定位权限，12+ 需附近设备权限",
        "h54n" to "?", "h54d" to "检查模块供电与波特率；打开自动重连可尝试恢复",
        "h55n" to "?", "h55d" to "设置页切换 UTF-8 / GBK，确保手机与模块两端编码一致",
        "h56n" to "?", "h56d" to "输入需为偶数个十六进制字符，支持空格、逗号与 0x 前缀",
        "h57n" to "?", "h57d" to "确认自定义 UUID 正确，或关闭自定义 UUID 让应用自动识别",
        "h58n" to "?", "h58d" to "开启后台保活通知并关闭电池优化；物理干扰与距离也会影响",
        "h59n" to "手柄输入配置", "h59d" to "组件配置中的手柄输入区块：可绑定手柄按键、扳机或摇杆；横向回中摇杆读取摇杆 X 轴，竖向读取 Y 轴",

        // 组件配置对话框
        "cfg_config" to "%s 配置", "cfg_deadzone" to "摇杆死区：%d dp（手指距中心 ≤ 此距离时一律视为 0,0）",
        "cfg_fixed" to "固定摇杆（关闭瞬移跟随）",
        "cfg_fixed_on" to "开启：圆心固定在组件原处，手指在圆内拖动把手",
        "cfg_fixed_off" to "关闭：手指按下时整个摇杆瞬移到手指处，松手后回到原处",
        "cfg_rate" to "发送节流间隔：%d ms（两个发送指令之间至少等待这么久）",
        "cfg_size" to "组件尺寸（= 触摸触发区域 = 视觉显示大小）：%d dp",
        "cfg_label_hint" to "%d/%d 个字符（除空格外 ≤8 个显示一行；9~16 个按奇偶均分两行，每行最多 8 个）",

        // 手柄输入配置
        "gp_title" to "手柄输入配置",
        "gp_no_device" to "未检测到蓝牙手柄，请在系统蓝牙设置中配对并连接",
        "gp_device" to "当前手柄：%s",
        "gp_learning" to "请操作手柄…",
        "gp_bind_button" to "绑定按键",
        "gp_bind_axis" to "绑定轴",
        "gp_choose_axis" to "选择要绑定的轴：",
        "gp_choose_button" to "选择要绑定的按键：",
        "gp_no_device_toast" to "未检测到蓝牙手柄，请先在系统蓝牙中连接",
        "gp_axis_left_x" to "左摇杆 X", "gp_axis_left_y" to "左摇杆 Y",
        "gp_axis_right_x" to "右摇杆 X", "gp_axis_right_y" to "右摇杆 Y",
        "gp_axis_l_trigger" to "左扳机", "gp_axis_r_trigger" to "右扳机",
        "gp_axis_hat_x" to "方向键 X", "gp_axis_hat_y" to "方向键 Y",
        "gp_btn_up" to "上", "gp_btn_down" to "下", "gp_btn_left" to "左", "gp_btn_right" to "右",
        "gp_role_trigger" to "按下触发", "gp_role_toggle" to "按下切换",
        "gp_role_on" to "开", "gp_role_off" to "关", "gp_role_macro" to "触发宏",
        "gp_role_x" to "X 轴", "gp_role_y" to "Y 轴", "gp_role_value" to "数值",
        "gp_role_positive" to "正向", "gp_role_negative" to "反向", "gp_role_stick" to "摇杆",

        // 组件规格说明
        "spec_button_t" to "按钮", "spec_button_b" to "按下立即发送一次；持续按住按「发送节流间隔」重复发送，松手立即停止。\n· 填了长按指令则发送长按指令，否则发送模板指令 {cmd}\n· 长按重复间隔可在组件配置中调整（默认 60 ms）",
        "spec_toggle_t" to "开关", "spec_toggle_b" to "点击切换开/关状态。开 → 发送 {cmd}；关 → 发送 {cmdLong}。",
        "spec_joystick_t" to "摇杆（360°）", "spec_joystick_b" to "手指在组件范围内任意方向拖动即实时发送 {x} {y}。\n· 原点（中心）发送 0,0\n· 拖到边缘 {x}/{y} 按比例发送 ±100\n· 指令模板示例：J,{x},{y}\n· 组件 size 越大 → 可拖动范围越大，但输出仍是 -100 ~ 100\n· 松手自动归零",
        "spec_sliderh_t" to "横向拖动条（递增 0→100）", "spec_sliderh_b" to "在组件范围内左右拖动。\n· 左端 = 0，右端 = 100，线性比例\n· 指令模板示例：S,{v}\n· 组件 size 不影响输出值",
        "spec_sliderv_t" to "竖向拖动条（递增 0→100）", "spec_sliderv_b" to "在组件范围内上下拖动。\n· 下端 = 0，上端 = 100，线性比例\n· 指令模板示例：S,{v}",
        "spec_springh_t" to "横向回中摇杆（对称 -100 ↔ 100）", "spec_springh_b" to "在组件范围内左右拖动。\n· 中心 = 0；向右拉 → +100；向左拉 → -100\n· 松手自动发送 0（回中）\n· 指令模板示例：L,{v}",
        "spec_springv_t" to "竖向回中摇杆（对称 -100 ↔ 100）", "spec_springv_b" to "在组件范围内上下拖动。\n· 中心 = 0；向上拉 → +100；向下拉 → -100\n· 松手自动发送 0（回中）",
        "spec_macro_t" to "宏按钮", "spec_macro_b" to "点击即执行绑定宏。宏由遥控页的\"宏录制\"按钮录制生成，\n录制时所有发出的指令被依次记录为宏步骤。",
        "spec_triggerpair_t" to "扳机合成轴（-100 ↔ 100）", "spec_triggerpair_b" to "专为蓝牙手柄设计：绑定左/右扳机两个轴，合成单一输出。\n· 左扳机（正）→ +100，右扳机（反）→ -100\n· 同时按则为差值\n· 指令模板示例：T,{v}",

        // 指令提示
        "hint_button" to "直接写要发送的字符串", "hint_joystick" to "可用 {x} {y} 占位（-100~100），默认 \"J,{x},{y}\"",
        "hint_slider" to "可用 {v} 占位（0~100），默认 \"S,{v}\"",
        "hint_spring" to "可用 {v} 占位（-100~100），默认 \"P,{v}\"",
        "hint_triggerpair" to "可用 {v} 占位（-100~100），默认 \"T,{v}\"",

        // 遥控 Toast
        "toast_not_connected" to "未连接蓝牙设备", "toast_macro_missing" to "宏不存在",
        "toast_macro_done" to "宏「%s」执行完成", "toast_record_start" to "开始录制，操作遥控按钮…",
        "toast_record_done" to "已录制 %d 步，按钮已添加", "toast_record_cancel" to "已取消录制",
        "toast_key_unset" to "该按键未配置指令", "toast_button_unset" to "按钮未配置", "toast_no_steps" to "未录制到任何指令",

        // 调试系统消息
        "sys_send_fail" to "发送失败：设备未连接", "sys_hex_invalid" to "十六进制格式无效，示例：AT → 41 54",
        "sys_loop_start" to "循环发送已开启，间隔 %s%s", "sys_loop_stopped" to "连接已断开，循环发送停止",
        "sys_loop_need_input" to "请先输入要循环发送的内容", "sys_loop_need_connect" to "设备未连接，无法循环发送",
        "sys_script_done" to "脚本执行完成，共 %d 条", "sys_script_stopped" to "连接已断开，脚本在第 %d 条停止",

        // 通知
        "notif_title" to "蓝牙串口调试助手", "notif_text" to "保持连接，点击返回应用",
        "notif_channel" to "蓝牙调试保活",
    )

    private val en = mapOf(
        // Navigation & titles
        "home" to "Home", "bluetooth" to "Bluetooth", "debug" to "Serial", "remote" to "Remote",
        "settings" to "Settings", "help" to "Help", "wave" to "Wave",
        "title_home" to "Bluetooth Remote", "title_devices" to "Bluetooth",
        "title_debug" to "Serial Debug", "title_remote" to "Remote", "title_settings" to "Settings",
        "title_help" to "Help · Icon Guide",

        // Connection state
        "state_connected" to "Connected", "state_connecting" to "Connecting…",
        "state_failed" to "Connection failed", "state_disconnected" to "Disconnected", "state_server" to "SPP Server",

        // Common buttons
        "btn_scan" to "Scan", "btn_stop" to "Stop", "btn_disconnect" to "Disconnect",
        "btn_server" to "Server", "btn_stop_server" to "Stop server", "btn_connect" to "Connect",
        "btn_save" to "Save", "btn_cancel" to "Cancel", "btn_ok" to "OK", "btn_close" to "Close",
        "btn_delete" to "Delete", "btn_edit" to "Edit", "btn_rename" to "Rename", "btn_add" to "Add",
        "btn_import" to "Import", "btn_export" to "Export", "btn_manage" to "Manage", "btn_done" to "Done",
        "btn_select_all" to "Select all", "btn_deselect_all" to "Deselect all", "btn_enable" to "Enable",
        "btn_start" to "Start", "btn_collapse" to "Collapse",

        // Devices
        "devices_current" to "Current connection", "devices_manual" to "Manual connect",
        "devices_manual_hint" to "Enter MAC, e.g. 3C:26:BE:AF:C1:D2",
        "devices_search" to "Search name / MAC / alias", "devices_list" to "Devices",
        "devices_scanning" to "Scanning for nearby devices…", "devices_idle" to "Tap Scan to search",
        "devices_bt_off" to "Bluetooth is off. Tap to enable", "devices_bonded" to "Paired",
        "devices_alias_title" to "Device alias", "devices_alias_label" to "Alias",
        "devices_mac_invalid" to "Invalid MAC address, e.g. 3C:26:BE:AF:C1:D2",
        "devices_bt_off_connect" to "Enable Bluetooth first", "devices_bt_unsupported" to "Bluetooth not supported",
        "devices_perm_denied" to "Scan permission denied, cannot scan devices",
        "set_uuid_invalid" to "Invalid UUID: use 4-digit hex (e.g. FFE0) or a full UUID",
        "type_classic" to "Classic", "type_unknown" to "Unknown",

        // Debug
        "debug_logs" to "Serial log", "debug_search_logs" to "Search log",
        "debug_quick" to "Quick commands", "debug_add_cmd" to "Add command",
        "debug_empty" to "No data yet", "debug_empty_hint" to "Connect a device to see TX/RX here",
        "debug_empty_filter" to "No data in this category",
        "debug_copy_all" to "Copy all", "debug_share" to "Share log", "debug_clear" to "Clear log",
        "debug_save" to "Save log", "debug_wave" to "Waveform", "debug_send_file" to "Send file",
        "debug_input_placeholder" to "Enter command, e.g. AT+NAME?",
        "debug_input_placeholder_hex" to "Hex, e.g. 41 54 0D 0A",
        "debug_hex_send" to "Hex send", "debug_newline" to "Line ending", "debug_loop" to "Cycle",
        "debug_loop_off" to "Cycle off", "debug_custom_loop" to "Custom cycle", "debug_script" to "Script",
        "debug_crc" to "CRC", "debug_history" to "History", "debug_no_history" to "No history",
        "debug_latest" to "Latest", "debug_copied" to "Copied", "debug_all_copied" to "All log copied",
        "debug_no_content" to "Nothing to copy", "debug_no_log_save" to "No log to save",
        "debug_no_log_share" to "No log to share", "debug_share_subject" to "Bluetooth serial log",
        "debug_share_chooser" to "Share serial log", "debug_save_chooser" to "Save / share log file",
        "debug_file_read_fail" to "Failed to read file: ", "debug_hex_invalid" to "Invalid hex format",
        "debug_send_fail" to "Send failed: not connected", "debug_script_title" to "Script sender",
        "debug_script_hint" to "One command per line", "debug_script_interval" to "Line interval (ms)",
        "debug_script_exec" to "Run", "debug_quick_add_hint" to "e.g. AT+BAUD=9600",
        "debug_quick_empty" to "No quick commands yet",
        "debug_quick_reset" to "Reset", "debug_custom_loop_title" to "Custom cycle",
        "debug_interval_ms" to "Interval (ms)", "debug_times" to "Times (0 = unlimited)",
        "debug_file_send_note" to "File %d bytes",
        "filter_all" to "All", "filter_tx" to "TX", "filter_rx" to "RX", "filter_sys" to "System",
        "debug_loop_close" to "Stop cycle", "debug_every" to "Every %s",

        // Settings
        "set_bt_module" to "Bluetooth module", "set_module_type" to "Module type",
        "set_mtu" to "BLE MTU", "set_mtu_default" to "Default (20-byte chunks)",
        "set_custom_uuid" to "Custom UUID", "set_service_uuid" to "Service UUID", "set_not_set" to "Not set",
        "set_comm" to "Communication", "set_newline" to "Line ending", "set_encoding" to "Encoding",
        "set_loop" to "Cycle send", "set_unlimited" to "Unlimited", "set_auto_reconnect" to "Auto-reconnect",
        "set_hex_display" to "Hex display", "set_general" to "General", "set_language" to "Language",
        "set_follow_system" to "Follow system", "set_keepalive" to "Keep-alive notification",
        "set_update" to "Update", "set_check_update" to "Check for updates", "set_checking" to "Checking…",
        "set_auto_update" to "Auto update",
        "set_auto_update_hint" to "Auto-downloads and prompts when GitHub publishes a new release with an APK.",
        "set_help" to "Help", "set_icons" to "Icon guide",
        "set_info" to "About", "set_author" to "Author", "set_copy" to "Copy",
        "set_macros_title" to "Recorded macros (used as macro buttons on the remote canvas)",
        "set_no_macro" to "No macros yet. Record one on the Remote page and it will be added as a macro button.",
        "set_choose_module" to "Select module type", "set_choose_newline" to "Select line ending",
        "set_choose_encoding" to "Select encoding (must match the module)",
        "set_rename_macro" to "Rename macro", "set_edit_macro" to "Edit macro steps: ",
        "set_add_step" to "+ Add step", "set_delay_ms" to "Delay ms", "set_cmd" to "Command",
        "set_new_version" to "New version available", "set_commit" to "Commit",
        "set_no_apk" to "No APK in the latest release. Visit the repository for details.",
        "set_download_install" to "Download & install", "set_repo" to "Repository",
        "set_latest" to "You're up to date", "set_check_fail" to "Update check failed: ",
        "set_network_error" to "Network error. Check your connection and try again.", "set_download_fail" to "Download failed: ",
        "set_install_permission" to "Allow \"Install unknown apps\" in system settings, then try again.",
        "set_about" to "Supports Classic SPP (HC-05/06) and auto-detection of many BLE modules",
        "set_loop_defaults" to "Cycle send defaults", "set_mtu_title" to "BLE MTU (empty = don't negotiate)",
        "set_mtu_range" to "Range 23–512. Chunks of MTU-3 after negotiation.",
        "set_uuid_title" to "Custom BLE UUID", "set_uuid_enable" to "Enable custom UUID",
        "set_uuid_write" to "Write UUID", "set_uuid_notify" to "Notify UUID (optional)",
        "set_language_title" to "Language",

        // Remote
        "remote_vertical" to "Portrait", "remote_vertical_desc" to "Portrait mode, hides navigation",
        "remote_landscape" to "Landscape", "remote_landscape_desc" to "Auto-rotates to landscape and hides system bars (immersive)",
        "remote_custom_v" to "Custom portrait", "remote_custom_h" to "Custom landscape",
        "remote_new_v" to "Custom +", "remote_new_v_desc" to "New portrait profile",
        "remote_new_h" to "Custom +", "remote_new_h_desc" to "New landscape profile",
        "remote_components" to " components", "remote_record" to "Record", "remote_stop_record" to "Stop",
        "remote_steps" to " steps", "remote_manage" to "Manage", "remote_export" to "Export",
        "remote_export_all" to "Exports all when none selected", "remote_import" to "Import",
        "remote_rename_cfg" to "Rename profile", "remote_delete_cfg" to "Delete profile",
        "remote_delete_confirm" to "Delete the selected ", "remote_delete_confirm2" to " profile(s)? This cannot be undone.",
        "remote_deleted" to "Deleted ", "remote_import_title" to "Import profiles",
        "remote_import_preview" to "Detected ", "remote_import_preview2" to " profile(s). They will be appended after import.",
        "remote_import_empty" to "Read from clipboard. Paste previously exported JSON if empty.",
        "remote_imported" to "Imported ", "remote_import_fail" to "Import failed",
        "remote_exported" to "Copied %d profile(s) as JSON", "remote_imported_toast" to "Imported %d profile(s)",
        "remote_deleted_toast" to "Deleted %d profile(s)",
        "remote_save_macro" to "Save macro", "remote_macro_name" to "Macro name",
        "remote_macro_hint" to "It will be added to the current profile as a macro button", "remote_save" to "Save",
        "remote_not_save" to "Don't save", "remote_choose_op" to "Choose an action",
        "macro_word" to "Macro",
        "remote_components_drawer" to "Components", "remote_add_component" to "Add component",
        "remote_existing" to "Existing", "remote_editor_hint" to "Drag to move, tap to configure",
        "remote_add_component_title" to "Add component",

        // Control canvas
        "cmp_button" to "Button", "cmp_toggle" to "Toggle", "cmp_joystick" to "Joystick (360°)",
        "cmp_slider_h" to "Slider (horizontal, 0→100)", "cmp_slider_v" to "Slider (vertical, 0→100)",
        "cmp_spring_h" to "Spring (horizontal, -100 ↔ 100)", "cmp_spring_v" to "Spring (vertical, -100 ↔ 100)",
        "cmp_macro" to "Macro button", "cmp_trigger_pair" to "Trigger pair (-100 ↔ 100)",
        "cmp_on" to "On", "cmp_off" to "Off", "cmp_config" to "Configuration",
        "cmp_bind_macro" to "Bind a macro (tap to run all recorded steps)",
        "cmp_no_macro" to "No macros yet. Record one on the Remote page first.", "cmp_unbind" to "Unbind",
        "cmp_label" to "Display name", "cmp_cmd_template" to "Command template",
        "cmp_long_cmd" to "Long-press command (optional)", "cmp_toggle_off_cmd" to "Off command (sent when toggled off)",
        "cmp_size" to "Component size (= touch area = visual size): ", "cmp_dp" to "dp",

        // Help
        "help_general" to "General / Top bar", "help_nav" to "Bottom navigation / Home",
        "help_devices" to "Bluetooth page", "help_debug" to "Serial debug page", "help_remote" to "Remote page",
        "help_settings" to "Settings page", "help_faq" to "FAQ / Troubleshooting",

        // Wave
        "wave_title" to "Realtime Waveform", "wave_points" to " pts", "wave_hint" to "Auto-parses numbers from received data, up to 4 channels. Lines without numbers are ignored.",

        // Home
        "home_features" to "Features", "home_system" to "System",
        "home_remote_desc" to "8 configurable controls with commands and macro recording",
        "home_debug_desc" to "AT commands, log viewer and quick commands",
        "home_bt_desc" to "Scan and connect Classic / BLE modules",
        "home_macros" to "Recorded macros (tap to run)",

        // Units
        "unit_bytes" to "bytes", "unit_times" to "times", "unit_profiles" to "profile(s)",

        // Accessibility
        "cd_favorite" to "Favorite", "cd_unfavorite" to "Unfavorite", "cd_alias" to "Set alias",
        "cd_settings" to "Settings", "cd_resume" to "Resume", "cd_pause" to "Pause", "cd_clear" to "Clear",
        "cd_edit_steps" to "Edit macro steps", "cd_send" to "Send", "cd_add" to "Add", "cd_delete" to "Delete",
        "cd_more" to "More", "cd_history" to "History", "cd_pause_scroll" to "Pause auto-scroll",
        "cd_resume_scroll" to "Resume auto-scroll", "cd_save_log" to "Save log", "cd_wave" to "Waveform",
        "cd_send_file" to "Send file",

        // Help items
        "h1n" to "Gear", "h1d" to "Settings entry; shown at top right of Home, Serial, and Remote pages",
        "h2n" to "Back arrow", "h2d" to "Go back or exit the current remote profile",
        "h3n" to "›", "h3d" to "Tap to open the next page",
        "h4n" to "● Green / Yellow / Red / Gray", "h4d" to "Connection state: connected / connecting / failed / disconnected; tap to open the Bluetooth page",
        "h5n" to "House", "h5d" to "Home",
        "h6n" to "Bluetooth", "h6d" to "Bluetooth page",
        "h7n" to "Terminal", "h7d" to "Serial debug page",
        "h8n" to "Gamepad", "h8d" to "Remote page",
        "h9n" to "▶", "h9d" to "Recorded macro; tap to run immediately",
        "h10n" to "Bluetooth", "h10d" to "Open the Bluetooth page, or indicates Bluetooth is off",
        "h11n" to "Radar", "h11d" to "Scanning for nearby devices",
        "h12n" to "Refresh", "h12d" to "Rescan devices",
        "h13n" to "Magnifier", "h13d" to "Search by name / MAC / alias",
        "h14n" to "Star", "h14d" to "Add/remove favorite; favorites show first",
        "h15n" to "Hollow star", "h15d" to "Not a favorite",
        "h16n" to "Pencil", "h16d" to "Set a device alias (long-press the star button)",
        "h17n" to "S", "h17d" to "Run this phone as an SPP server awaiting clients",
        "h18n" to "×", "h18d" to "Disconnect",
        "h19n" to "↓", "h19d" to "Auto-scroll / jump to the latest log",
        "h20n" to "⋮", "h20d" to "More actions (copy all, share, clear log)",
        "h21n" to "Copy", "h21d" to "Copy all log",
        "h22n" to "Share", "h22d" to "Share the serial log",
        "h23n" to "Trash", "h23d" to "Clear log",
        "h24n" to "+", "h24d" to "Add a quick command",
        "h25n" to "Send", "h25d" to "Send the input content",
        "h26n" to "Clock", "h26d" to "Command history",
        "h27n" to "HEX", "h27d" to "Hex display/send; converts text to bytes using the current encoding",
        "h28n" to "Magnifier", "h28d" to "Filter log by keyword",
        "h29n" to "Save", "h29d" to "Save log as a txt file and share",
        "h30n" to "Chart", "h30d" to "Realtime waveform: parses received values into multi-channel curves",
        "h31n" to "Paperclip", "h31d" to "Read a local file and send its raw bytes",
        "h32n" to "↻", "h32d" to "Repeat-send the input at a set interval and count",
        "h33n" to "≡", "h33d" to "One command per line, sent in order with an interval",
        "h34n" to "#", "h34d" to "Compute CRC32 of the input and append it",
        "h35n" to "Gamepad", "h35d" to "Remote profiles",
        "h36n" to "Pencil", "h36d" to "Edit profile or layout",
        "h37n" to "+", "h37d" to "New profile or add component",
        "h38n" to "Back arrow", "h38d" to "Exit remote/editor page",
        "h39n" to "Red dot", "h39d" to "Recording; the number shows recorded steps",
        "h40n" to "Hamburger", "h40d" to "Open the component list menu",
        "h41n" to "Trash", "h41d" to "Delete component",
        "h42n" to "Export", "h42d" to "Copy all remote profiles as JSON",
        "h43n" to "Import", "h43d" to "Paste profile JSON from clipboard",
        "h44n" to "Manage / Done", "h44d" to "Enter or exit batch management mode",
        "h45n" to "Select all / checkbox", "h45d" to "Select all or individual profiles in manage mode, then delete",
        "h46n" to "Pencil", "h46d" to "Rename macro",
        "h47n" to "Hamburger", "h47d" to "Edit macro step delays and commands",
        "h48n" to "Trash", "h48d" to "Delete macro",
        "h49n" to "M", "h49d" to "BLE MTU negotiation bytes",
        "h50n" to "U", "h50d" to "Custom BLE service and characteristic UUIDs",
        "h51n" to "Language", "h51d" to "UI language: follow system / Chinese / English",
        "h52n" to "Notification", "h52d" to "Keep-alive notification to reduce background disconnects",
        "h53n" to "?", "h53d" to "Ensure the module is powered and discoverable; Android 11- needs location permission, 12+ needs nearby-devices permission",
        "h54n" to "?", "h54d" to "Check power and baud rate; enable auto-reconnect to recover",
        "h55n" to "?", "h55d" to "Switch UTF-8 / GBK in Settings so both ends match",
        "h56n" to "?", "h56d" to "Input must be an even number of hex digits; space, comma, and 0x prefix are supported",
        "h57n" to "?", "h57d" to "Verify custom UUIDs, or disable them to auto-detect",
        "h58n" to "?", "h58d" to "Enable keep-alive notification and disable battery optimization; interference and distance also matter",
        "h59n" to "Gamepad input", "h59d" to "The gamepad section in component config: bind buttons, triggers or sticks. A horizontal spring reads the stick X axis; a vertical spring reads Y.",

        // Component config dialog
        "cfg_config" to "%s configuration", "cfg_deadzone" to "Joystick deadzone: %d dp (distances from center within this are treated as 0,0)",
        "cfg_fixed" to "Fixed joystick (disable teleport-follow)",
        "cfg_fixed_on" to "On: center stays at the component; drag the knob inside the circle",
        "cfg_fixed_off" to "Off: the joystick jumps to your finger on press and returns on release",
        "cfg_rate" to "Send throttle: %d ms (minimum gap between two sends)",
        "cfg_size" to "Component size (= touch area = visual size): %d dp",
        "cfg_label_hint" to "%d/%d characters (≤8 shows one line; 9-16 splits into two lines of ≤8 each)",

        // Gamepad input config
        "gp_title" to "Gamepad input",
        "gp_no_device" to "No gamepad detected. Pair one in system Bluetooth settings",
        "gp_device" to "Gamepad: %s",
        "gp_learning" to "Operate the gamepad…",
        "gp_bind_button" to "Bind button",
        "gp_bind_axis" to "Bind axis",
        "gp_choose_axis" to "Choose an axis to bind:",
        "gp_choose_button" to "Choose a button to bind:",
        "gp_no_device_toast" to "No gamepad detected. Connect one in system Bluetooth first",
        "gp_axis_left_x" to "Left stick X", "gp_axis_left_y" to "Left stick Y",
        "gp_axis_right_x" to "Right stick X", "gp_axis_right_y" to "Right stick Y",
        "gp_axis_l_trigger" to "Left trigger", "gp_axis_r_trigger" to "Right trigger",
        "gp_axis_hat_x" to "D-pad X", "gp_axis_hat_y" to "D-pad Y",
        "gp_btn_up" to "Up", "gp_btn_down" to "Down", "gp_btn_left" to "Left", "gp_btn_right" to "Right",
        "gp_role_trigger" to "Press", "gp_role_toggle" to "Toggle",
        "gp_role_on" to "On", "gp_role_off" to "Off", "gp_role_macro" to "Macro",
        "gp_role_x" to "X axis", "gp_role_y" to "Y axis", "gp_role_value" to "Value",
        "gp_role_positive" to "Positive", "gp_role_negative" to "Negative", "gp_role_stick" to "Stick",

        // Component spec cards
        "spec_button_t" to "Button", "spec_button_b" to "Press to send immediately; keep holding to repeat at the send throttle interval; release to stop.\n· Sends the long-press command if set, otherwise the template command {cmd}\n· The repeat interval is configurable per component (default 60 ms)",
        "spec_toggle_t" to "Toggle", "spec_toggle_b" to "Tap to switch on/off. On → sends {cmd}; off → sends {cmdLong}.",
        "spec_joystick_t" to "Joystick (360°)", "spec_joystick_b" to "Drag in any direction to send {x} {y} in real time.\n· Center sends 0,0\n· At the edge {x}/{y} scale to ±100\n· Template example: J,{x},{y}\n· A larger size gives a wider range, but output stays -100 ~ 100\n· Releases back to zero",
        "spec_sliderh_t" to "Slider (horizontal, 0→100)", "spec_sliderh_b" to "Drag left/right.\n· Left = 0, right = 100, linear\n· Template example: S,{v}\n· Size does not affect the output value",
        "spec_sliderv_t" to "Slider (vertical, 0→100)", "spec_sliderv_b" to "Drag up/down.\n· Bottom = 0, top = 100, linear\n· Template example: S,{v}",
        "spec_springh_t" to "Spring (horizontal, -100 ↔ 100)", "spec_springh_b" to "Drag left/right.\n· Center = 0; right → +100; left → -100\n· Releases back to 0 (centered)\n· Template example: L,{v}",
        "spec_springv_t" to "Spring (vertical, -100 ↔ 100)", "spec_springv_b" to "Drag up/down.\n· Center = 0; up → +100; down → -100\n· Releases back to 0 (centered)",
        "spec_macro_t" to "Macro button", "spec_macro_b" to "Tap to run the bound macro. Macros are recorded via the Record button on the Remote page;\nall sent commands are recorded as macro steps.",
        "spec_triggerpair_t" to "Trigger pair (-100 ↔ 100)", "spec_triggerpair_b" to "Designed for gamepads: bind both triggers into a single output.\n· Left trigger (positive) → +100, right trigger (negative) → -100\n· Pressing both yields the difference\n· Template example: T,{v}",

        // Command hints
        "hint_button" to "The string to send", "hint_joystick" to "{x} {y} placeholders (-100~100), default \"J,{x},{y}\"",
        "hint_slider" to "{v} placeholder (0~100), default \"S,{v}\"",
        "hint_spring" to "{v} placeholder (-100~100), default \"P,{v}\"",
        "hint_triggerpair" to "{v} placeholder (-100~100), default \"T,{v}\"",

        // Remote toasts
        "toast_not_connected" to "Not connected to Bluetooth", "toast_macro_missing" to "Macro not found",
        "toast_macro_done" to "Macro \"%s\" finished", "toast_record_start" to "Recording. Operate the remote…",
        "toast_record_done" to "Recorded %d steps; button added", "toast_record_cancel" to "Recording cancelled",
        "toast_key_unset" to "This key has no command", "toast_button_unset" to "Button not configured", "toast_no_steps" to "Nothing was recorded",

        // Debug system messages
        "sys_send_fail" to "Send failed: not connected", "sys_hex_invalid" to "Invalid hex format, e.g. AT → 41 54",
        "sys_loop_start" to "Cycle started, interval %s%s", "sys_loop_stopped" to "Disconnected, cycle stopped",
        "sys_loop_need_input" to "Enter content to repeat first", "sys_loop_need_connect" to "Not connected, cannot repeat",
        "sys_script_done" to "Script finished, %d sent", "sys_script_stopped" to "Disconnected, script stopped at %d",

        // Notification
        "notif_title" to "Bluetooth Serial Assistant", "notif_text" to "Keeping connection alive. Tap to return",
        "notif_channel" to "Bluetooth Keep-alive",
    )

    fun text(key: String, language: String): String {
        val useEn = when (language) {
            "en" -> true
            "zh" -> false
            else -> Locale.getDefault().language != "zh"
        }
        return (if (useEn) en[key] else zh[key]) ?: (zh[key] ?: key)
    }

    // ---------------- 枚举标签翻译 ----------------

    fun controlKindLabel(kind: ControlKind, language: String): String = when (kind) {
        ControlKind.BUTTON -> text("cmp_button", language)
        ControlKind.TOGGLE -> text("cmp_toggle", language)
        ControlKind.JOYSTICK -> text("cmp_joystick", language)
        ControlKind.SLIDER_H -> text("cmp_slider_h", language)
        ControlKind.SLIDER_V -> text("cmp_slider_v", language)
        ControlKind.SPRING_H -> text("cmp_spring_h", language)
        ControlKind.SPRING_V -> text("cmp_spring_v", language)
        ControlKind.MACRO -> text("cmp_macro", language)
    }

    fun modulePresetLabel(preset: ModulePreset, language: String): String {
        val useEn = when (language) { "en" -> true; "zh" -> false; else -> Locale.getDefault().language != "zh" }
        return if (!useEn) preset.label else when (preset) {
            ModulePreset.AUTO -> "Auto"
            ModulePreset.HC05 -> "HC-05 (Classic SPP)"
            ModulePreset.HC06 -> "HC-06 (Classic SPP)"
            ModulePreset.HC08 -> "HC-08 (BLE)"
            ModulePreset.JDY -> "JDY-31/33 (BLE)"
            ModulePreset.HM10 -> "HM-10/CC2541 (BLE)"
            ModulePreset.NORDIC_UART -> "Nordic UART (BLE)"
            ModulePreset.GENERIC_BLE -> "Generic BLE"
        }
    }

    fun encodingLabel(enc: TextEncoding, language: String): String {
        val useEn = when (language) { "en" -> true; "zh" -> false; else -> Locale.getDefault().language != "zh" }
        return if (!useEn) enc.label else when (enc) {
            TextEncoding.UTF8 -> "UTF-8"
            TextEncoding.GBK -> "GBK (Chinese)"
        }
    }

    // ---------------- 手柄输入标签翻译 ----------------

    fun gamepadButtonLabel(button: GamepadButton, language: String): String = when (button) {
        GamepadButton.DPAD_UP -> text("gp_btn_up", language)
        GamepadButton.DPAD_DOWN -> text("gp_btn_down", language)
        GamepadButton.DPAD_LEFT -> text("gp_btn_left", language)
        GamepadButton.DPAD_RIGHT -> text("gp_btn_right", language)
        else -> button.label
    }

    fun gamepadAxisLabel(axis: GamepadAxis, language: String): String = when (axis) {
        GamepadAxis.LEFT_X -> text("gp_axis_left_x", language)
        GamepadAxis.LEFT_Y -> text("gp_axis_left_y", language)
        GamepadAxis.RIGHT_X -> text("gp_axis_right_x", language)
        GamepadAxis.RIGHT_Y -> text("gp_axis_right_y", language)
        GamepadAxis.L_TRIGGER -> text("gp_axis_l_trigger", language)
        GamepadAxis.R_TRIGGER -> text("gp_axis_r_trigger", language)
        GamepadAxis.HAT_X -> text("gp_axis_hat_x", language)
        GamepadAxis.HAT_Y -> text("gp_axis_hat_y", language)
    }

    fun buttonRoleLabel(role: ButtonRole, language: String): String = when (role) {
        ButtonRole.TRIGGER -> text("gp_role_trigger", language)
        ButtonRole.TOGGLE -> text("gp_role_toggle", language)
        ButtonRole.ON -> text("gp_role_on", language)
        ButtonRole.OFF -> text("gp_role_off", language)
        ButtonRole.MACRO -> text("gp_role_macro", language)
        ButtonRole.POSITIVE -> text("gp_role_positive", language)
        ButtonRole.NEGATIVE -> text("gp_role_negative", language)
    }

    fun axisRoleLabel(role: AxisRole, language: String): String = when (role) {
        AxisRole.X -> text("gp_role_x", language)
        AxisRole.Y -> text("gp_role_y", language)
        AxisRole.VALUE -> text("gp_role_value", language)
        AxisRole.POSITIVE -> text("gp_role_positive", language)
        AxisRole.NEGATIVE -> text("gp_role_negative", language)
        AxisRole.TRIGGER -> text("gp_role_trigger", language)
        AxisRole.STICK -> text("gp_role_stick", language)
    }
}
