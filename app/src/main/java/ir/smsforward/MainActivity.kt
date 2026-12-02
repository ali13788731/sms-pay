package ir.smsforward

import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.color.MaterialColors
import ir.smsforward.databinding.ActivityMainBinding
import ir.smsforward.databinding.ItemRuleBinding

class MainActivity : BaseActivity() {

    private lateinit var b: ActivityMainBinding
    private lateinit var prefs: Prefs

    override val rootView: View get() = b.root

    /** true وقتی مقدارها از کد تنظیم می‌شوند تا شنونده‌ها دوباره ذخیره نکنند */
    private var binding = false

    /** تعداد قانون‌هایی که نمایش داده می‌شوند (صفحه‌بندی) */
    private var shown = PAGE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        setSupportActionBar(b.toolbar)
        val nav = BottomNav.create(this, BottomNav.Tab.HOME)
        b.root.addView(nav)
        applyEdgeToEdge(b.root, b.topBar, b.scroll, nav)
        prefs = Prefs(this)

        b.switchEnabled.setOnCheckedChangeListener { _, checked ->
            if (binding) return@setOnCheckedChangeListener
            if (checked) tryEnable() else {
                // خاموش‌شدن کلید اصلی یعنی همه‌ی قانون‌ها هم غیرفعال می‌شوند
                if (!prefs.disableAll()) {
                    showErrors(R.string.error_title, listOf(getString(R.string.err_save_failed)))
                }
                render()
            }
        }
        b.btnAddRule.setOnClickListener {
            if (!Premium.isActive(this) && prefs.rules().size >= Premium.FREE_MAX_RULES) {
                showPremium(Feature.MULTI_RULE)
            } else {
                openEditor(null, false)
            }
        }
        b.btnMoreRules.setOnClickListener {
            shown += PAGE
            render()
        }
        b.root.postDelayed({ if (!isFinishing && !isDestroyed) AdvancedIntro.maybeShow(this) }, 700)
        b.cardStatus.setOnClickListener { if (b.switchEnabled.isEnabled) b.switchEnabled.performClick() }
        b.planPill.setOnClickListener { openSubscription() }
        b.btnNews.setOnClickListener { openStore() }
    }

    override fun onResume() {
        super.onResume()
        Premium.reconcile(this)
        // بی‌صدا از بازار می‌پرسیم؛ این‌طور اطلاعات قبلی اشتراک (بعد از نصب مجدد) هم برمی‌گردد
        LicenseManager.sync(this) {
            if (!isFinishing && !isDestroyed) render()
        }
        // مبلغ و مدت طرح‌ها از بازار به‌روز می‌شود (فقط اگر اطلاعات کهنه باشد)
        LicenseManager.refreshPlans(this) { if (!isFinishing && !isDestroyed) render() }
        // اگر کاربر دسترسی‌ها را از تنظیمات سیستم لغو کرده باشد
        if (prefs.masterWanted && !hasSmsPermissions()) {
            prefs.disableAll()
            snack(R.string.perm_revoked)
        }
        render()
    }

    override fun onTick(remainingMs: Long?) {
        // تایمر پایان اشتراک در صفحه‌ی اول (هر ثانیه)
        val cur = SubscriptionStore.current(this)
        if (remainingMs != null && cur != null) {
            b.planPillText.text =
                getString(R.string.plan_pill_active_timer, cur.plan.title(this), Countdown.format(this, remainingMs))
            b.premiumSub.text = lx("{0} · {1} مانده", cur.plan.title(this), Countdown.format(this, remainingMs))
        }
    }

    override fun onSmsPermissionsDenied() = render()

    override fun onPremiumChanged() = render()

    private fun openSubscription() = startActivity(Intent(this, SubscriptionActivity::class.java))

    /** گزارش ارسال‌ها مخصوص اشتراک است */
    private fun openLog() {
        if (Premium.isActive(this)) startActivity(Intent(this, LogActivity::class.java))
        else showPremium(Feature.LOG)
    }

    private fun openStore() {
        val url = prefs.newsUrl
        val i = when {
            LicenseManager.bazaarInstalled(this) ->
                Intent(Intent.ACTION_VIEW, Uri.parse("bazaar://details?id=${packageName}")).setPackage("com.farsitel.bazaar")
            url.isNotBlank() -> Intent(Intent.ACTION_VIEW, Uri.parse(url))
            else -> return
        }
        try {
            startActivity(i)
        } catch (e: Exception) {
            snack(R.string.upd_no_browser)
        }
    }

    private fun openEditor(id: String?, enableMaster: Boolean) {
        startActivity(Intent(this, RuleActivity::class.java).apply {
            if (id != null) putExtra(RuleActivity.EXTRA_RULE_ID, id)
            if (enableMaster) putExtra(RuleActivity.EXTRA_ENABLE_MASTER, true)
        })
    }

    // ------------------------------------------------------------------ نمایش

    private fun render() {
        val premium = Premium.isActive(this)
        val multi = SimInfo.multi(this)
        val on = prefs.enabled
        val rules = prefs.rules()
        val runCount = Premium.runnable(this, rules).size

        binding = true
        b.switchEnabled.isChecked = on
        binding = false

        b.statusSubtitle.text = when {
            !on -> getString(R.string.status_off)
            runCount == 0 -> getString(R.string.status_no_active)
            else -> getString(R.string.status_on, Fa.num(runCount))
        }

        renderPlan(premium)

        // نسخه‌ی جدید اختیاری
        val newsOn = prefs.newsCode > UpdateChecker.installedCode(this) && UpdateGate.state(this) == UpdateGate.State.OK
        b.cardNews.isVisible = newsOn
        if (newsOn) {
            val name = prefs.newsName.ifBlank { prefs.newsCode.toString() }
            b.newsTitle.text = getString(R.string.news_title, name)
            val ch = prefs.newsChanges
            b.newsText.text = if (ch.isEmpty()) getString(R.string.promo_update_text)
            else getString(R.string.news_text, ch.joinToString("\n") { "• ${it}" })
        }

        // تا وقتی ارسال خودکار روشن نشده، قانون‌ها اصلاً نمایش داده نمی‌شوند
        b.rulesSection.isVisible = on
        b.rulesHint.isVisible = !on

        val locked = !premium && rules.size >= Premium.FREE_MAX_RULES
        b.btnAddRule.setIconResource(if (locked) R.drawable.ic_lock else R.drawable.ic_add)
        renderRules(rules, on, premium, multi)
    }

    private var ringStarted = false

    /** نشان طلایی «پریمیوم فعال» روی صفحه‌ی اصلی: بعد از خرید یا فعال‌شدن اشتراک رایگان دیده می‌شود */
    private fun renderPremiumBanner(premium: Boolean) {
        b.premiumBanner.isVisible = premium
        if (!premium) return
        val cur = SubscriptionStore.current(this)
        val left = Countdown.remaining(this)
        b.premiumTitle.text = lx("👑 پریمیوم فعال است")
        b.premiumSub.text = when {
            cur != null && left != null -> lx("{0} · {1} مانده", cur.plan.title(this), Countdown.format(this, left))
            cur != null -> cur.plan.title(this)
            else -> lx("همه‌ی امکانات ویژه برایتان باز است")
        }
        b.premiumBanner.setOnClickListener { openSubscription() }
        if (!ringStarted) {
            ringStarted = true
            val ring = b.premiumRing
            ring.animate().scaleX(1.14f).scaleY(1.14f).alpha(0.3f).setDuration(1200).withEndAction(object : Runnable {
                override fun run() {
                    if (isFinishing || isDestroyed) return
                    val grow = ring.scaleX < 1.05f
                    ring.animate().scaleX(if (grow) 1.14f else 1f).scaleY(if (grow) 1.14f else 1f)
                        .alpha(if (grow) 0.3f else 1f).setDuration(1200).withEndAction(this).start()
                }
            }).start()
        }
    }

    private fun renderPlan(premium: Boolean) {
        renderPremiumBanner(premium)
        if (premium) {
            val cur = SubscriptionStore.current(this)
            b.planPillIcon.setImageResource(R.drawable.ic_verified)
            val left = Countdown.remaining(this)
            b.planPillText.text = if (cur != null && left != null) {
                getString(R.string.plan_pill_active_timer, cur.plan.title(this), Countdown.format(this, left))
            } else getString(R.string.plan_pill_active_simple)
        } else {
            b.planPillIcon.setImageResource(R.drawable.ic_crown)
            b.planPillText.setText(R.string.plan_pill_free)
        }
    }

    private fun featureOf(u: Use?): Feature = when (u) {
        Use.SIM_RECV -> Feature.SIM_RECV
        Use.SIM_SEND -> Feature.SIM_SEND
        Use.SENDERS -> Feature.SENDERS
        Use.MULTI_TARGET -> Feature.TARGETS
        Use.TEMPLATE -> Feature.TEMPLATE
        Use.CHANNEL -> Feature.CHANNELS
        Use.ADV_FILTER -> Feature.ADV_FILTER
        Use.SCHEDULE -> Feature.SCHEDULE
        Use.NOTIF_SRC -> Feature.NOTIF_SRC
        else -> Feature.MULTI_RULE
    }

    private fun blockMessage(block: Block): String {
        val uses = block.uses.joinToString(Loc.sep) { getString(it.label) }
        return when (block.kind) {
            Block.Kind.EXPIRED -> getString(R.string.block_expired, uses)
            Block.Kind.PREMIUM_USE -> getString(R.string.block_premium_use, uses)
            Block.Kind.EXTRA_RULE -> getString(R.string.block_extra_rule)
            Block.Kind.USER_OFF -> getString(R.string.block_user_off)
        }
    }

    private fun renderRules(rules: List<Rule>, masterOn: Boolean, premium: Boolean, multi: Boolean) {
        b.emptyRules.isVisible = rules.isEmpty()
        b.rulesList.removeAllViews()
        val visible = rules.take(shown)
        b.btnMoreRules.isVisible = rules.size > visible.size
        b.btnMoreRules.text = getString(R.string.rules_more, Fa.num(rules.size - visible.size))
        // یک‌بار برای همه‌ی کارت‌ها (خواندن کانال‌ها رمزگشایی دارد)
        val channelsById = ChannelStore.all(this).associateBy { it.id }
        visible.forEachIndexed { index, rule ->
            val row = ItemRuleBinding.inflate(layoutInflater, b.rulesList, false)
            row.ruleName.text = rule.displayName(this, index)

            // ----- از: فرستنده‌ها
            row.chipsFrom.removeAllViews()
            if (rule.allSenders) {
                addChip(row.chipsFrom, Dest(getString(R.string.sum_all_senders), R.drawable.ic_inbox))
            } else if (rule.senders.isEmpty()) {
                addChip(row.chipsFrom, Dest(getString(R.string.sum_n_senders, Fa.num(0)), R.drawable.ic_inbox))
            } else {
                addDests(row.chipsFrom, rule.senders.map { Dest(bidi(it), R.drawable.ic_contacts) })
            }

            // ----- به: شماره‌ها + کانال‌ها (تلگرام، ایتا، بله، …). اگر هیچ مقصدی نباشد هشدار کوتاه
            val dests = ArrayList<Dest>()
            rule.targets.forEach { dests.add(Dest(bidi(it), R.drawable.ic_phone)) }
            rule.channelIds.mapNotNull { channelsById[it] }.forEach { ch ->
                dests.add(Dest(channelLabel(ch), channelIcon(ch.type), accent = true, dim = !ch.enabled))
            }
            row.chipsTo.removeAllViews()
            if (dests.isEmpty()) {
                addChip(row.chipsTo, Dest(getString(R.string.sum_no_dest), R.drawable.ic_warning, warn = true))
            } else {
                addDests(row.chipsTo, dests)
            }

            // ----- سیم ۱ / سیم ۲ فقط وقتی گوشی دو سیم‌کارته است (یا قانون از آن‌ها استفاده می‌کند)
            val simInfo = multi || rule.recvSim != 0 || rule.sendSim != 0
            row.rowSim.isVisible = simInfo
            row.chipsSim.removeAllViews()
            if (simInfo) {
                addChip(
                    row.chipsSim,
                    Dest(getString(R.string.sum_sims, simName(rule.recvSim, true), simName(rule.sendSim, false)), R.drawable.ic_sim)
                )
            }

            val block = Premium.blockOf(this, rule, rules, premium, multi)
            row.blockBox.isVisible = block != null
            if (block != null) {
                row.blockText.text = blockMessage(block)
                val feat = when (block.kind) {
                    Block.Kind.USER_OFF -> Feature.TOGGLE
                    Block.Kind.EXPIRED -> null
                    else -> featureOf(block.uses.firstOrNull())
                }
                row.btnBlockBuy.setOnClickListener { showPremium(feat) }
            }

            binding = true
            row.ruleSwitch.isChecked = if (premium) rule.enabled else (block == null)
            binding = false
            row.ruleSwitch.isEnabled = masterOn
            row.root.alpha = if (row.ruleSwitch.isChecked) 1f else 0.7f
            if (premium) {
                row.ruleSwitch.setOnCheckedChangeListener { _, checked ->
                    if (binding) return@setOnCheckedChangeListener
                    val wasOn = prefs.enabled
                    if (!prefs.setRuleEnabled(rule.id, checked)) {
                        showErrors(R.string.error_title, listOf(getString(R.string.err_save_failed)))
                    }
                    if (wasOn && !prefs.enabled) snack(R.string.auto_off_no_rules)
                    render()
                }
            } else {
                // روشن/خاموش‌کردن قانون مخصوص اشتراک است
                row.ruleSwitch.setOnTouchListener { _, ev ->
                    if (ev.action == MotionEvent.ACTION_UP) showPremium(Feature.TOGGLE)
                    true
                }
            }
            row.ruleDelete.contentDescription = getString(R.string.rule_delete)
            row.ruleDelete.setOnClickListener { confirmDelete(rule, rule.displayName(this, index)) }
            // ویرایش قانون مخصوص اشتراک است؛ حذف همیشه آزاد است
            row.root.setOnClickListener {
                if (premium) openEditor(rule.id, false) else showPremium(Feature.EDIT_RULE)
            }
            b.rulesList.addView(row.root)
        }
    }

    // ------------------------------------------------------------------ چیپ‌های کارت قانون

    /** یک چیپ اطلاعاتی: [accent] کانال اینترنتی، [warn] هشدار، [dim] کانال خاموش */
    private class Dest(
        val text: String,
        val icon: Int,
        val accent: Boolean = false,
        val warn: Boolean = false,
        val dim: Boolean = false
    )

    private fun addChip(group: ChipGroup, d: Dest) {
        val chip = layoutInflater.inflate(R.layout.chip_rule, group, false) as Chip
        chip.text = d.text
        chip.isClickable = false
        chip.isFocusable = false
        val (bg, fg) = when {
            d.warn -> ContextCompat.getColor(this, R.color.warn_container) to ContextCompat.getColor(this, R.color.on_warn_container)
            d.accent -> MaterialColors.getColor(chip, com.google.android.material.R.attr.colorPrimaryContainer) to
                MaterialColors.getColor(chip, com.google.android.material.R.attr.colorOnPrimaryContainer)
            else -> MaterialColors.getColor(chip, com.google.android.material.R.attr.colorSurfaceVariant) to
                MaterialColors.getColor(chip, com.google.android.material.R.attr.colorOnSurface)
        }
        chip.chipBackgroundColor = ColorStateList.valueOf(bg)
        chip.setTextColor(fg)
        if (d.icon != 0) {
            chip.setChipIconResource(d.icon)
            chip.chipIconTint = ColorStateList.valueOf(fg)
            chip.isChipIconVisible = true
        } else {
            chip.isChipIconVisible = false
        }
        if (d.dim) chip.alpha = 0.5f
        group.addView(chip)
    }

    /** حداکثر [MAX_CHIPS] چیپ؛ بقیه به شکل «+۲» */
    private fun addDests(group: ChipGroup, list: List<Dest>) {
        list.take(MAX_CHIPS).forEach { addChip(group, it) }
        if (list.size > MAX_CHIPS) {
            addChip(group, Dest(getString(R.string.sum_more_chip, Fa.num(list.size - MAX_CHIPS)), 0))
        }
    }

    private fun channelIcon(t: ChannelType): Int = when (t) {
        ChannelType.EMAIL -> R.drawable.ic_message
        ChannelType.NTFY -> R.drawable.ic_bell
        ChannelType.WEBHOOK -> R.drawable.ic_tools
        else -> R.drawable.ic_send
    }

    /** مثلاً «تلگرام» یا «ایتا · پدر»: نوع کانال همیشه مشخص است */
    private fun channelLabel(ch: Channel): String {
        val type = ch.type.title.substringBefore(" (")
        val name = ch.name.trim()
        return when {
            name.isBlank() || name == ch.type.title || name.contains(type, ignoreCase = true) -> bidi(name.ifBlank { type })
            else -> bidi("$type · $name")
        }
    }

    private fun confirmDelete(rule: Rule, name: String) {
        AppDialog.confirm(this, name, getString(R.string.rule_delete_confirm), getString(R.string.rule_delete), dangerous = true) {
            val wasOn = prefs.enabled
            if (!prefs.deleteRule(rule.id)) {
                showErrors(R.string.error_title, listOf(getString(R.string.err_save_failed)))
            }
            if (wasOn && !prefs.enabled) snack(R.string.auto_off_no_rules)
            render()
        }
    }

    private companion object {
        const val PAGE = 10
        const val MAX_CHIPS = 3
    }

    private fun simName(v: Int, recv: Boolean): String = when (v) {
        1 -> getString(R.string.chip_sim1)
        2 -> getString(R.string.chip_sim2)
        else -> getString(if (recv) R.string.chip_all_sims else R.string.chip_send_same)
    }

    // ------------------------------------------------------------------ عملیات

    /**
     * روشن‌کردن ارسال خودکار: اگر قانونی وجود دارد همان‌ها برمی‌گردند؛
     * وگرنه صفحه‌ی «قانون جدید» باز می‌شود و کلید فقط با ذخیره‌شدن آن روشن می‌شود.
     */
    private fun tryEnable() {
        withSmsPermissions {
            if (!prefs.enableWithExisting()) openEditor(null, true)
            render()
        }
        render() // تا ذخیره‌شدن قانون، کلید در حالت خاموش می‌ماند
    }
}
