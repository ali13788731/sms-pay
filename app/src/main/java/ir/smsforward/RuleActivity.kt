package ir.smsforward

import android.content.Intent
import android.os.Bundle
import android.provider.ContactsContract
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import ir.smsforward.databinding.ActivityRuleBinding

/**
 * ساخت و ویرایش یک قانون. هیچ‌چیز خودکار ذخیره نمی‌شود؛ فقط با دکمه‌ی «ذخیره»،
 * و اگر خطایی باشد، همه‌ی خطاها با هم و دقیق نمایش داده می‌شود.
 */
class RuleActivity : BaseActivity() {

    private lateinit var b: ActivityRuleBinding
    private lateinit var prefs: Prefs

    override val rootView: View get() = b.root

    private var editing: Rule? = null
    private lateinit var adv: RuleAdvanced
    private var ruleId = ""
    private var initialSnapshot = ""
    private var ruleEnabled = true

    /** اشتراک فعال است؟ (در onCreate/onResume/بعد از خرید به‌روز می‌شود) */
    private var premium = false

    /** گوشی دو سیمکارتِ روشن دارد؟ فقط آن‌وقت بخش‌های سیم ۱/۲ نشان داده می‌شود */
    private var multi = false
    private var reverting = false

    /** از کلید «ارسال خودکار» آمده‌ایم: ذخیره‌ی این قانون، ارسال خودکار را روشن می‌کند */
    private var enableMaster = false

    private lateinit var targetAdapter: SuggestAdapter
    private lateinit var senderAdapter: SuggestAdapter

    private val recvIds get() = listOf(b.recvAll.id, b.recvSim1.id, b.recvSim2.id)
    private val sendIds get() = listOf(b.sendSame.id, b.sendSim1.id, b.sendSim2.id)
    private val filterIds get() = listOf(b.filterAll.id, b.filterListed.id)

    private enum class Field { NAME, SENDERS, TARGETS, TEMPLATE, ADV }

    /** نتیجه‌ی خواندن فرم: قانون ساخته‌شده و خطاها (به تفکیک بخش) */
    private class Parsed(val rule: Rule, val errors: Map<Field, List<String>>) {
        val all get() = errors.values.flatten()
    }

    // ------------------------------------------------------------------ چرخه‌ی حیات

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityRuleBinding.inflate(layoutInflater)
        setContentView(b.root)
        setSupportActionBar(b.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        applyEdgeToEdgeBar(b.root, b.topBar, b.bottomBar)
        prefs = Prefs(this)
        premium = Premium.isActive(this)
        multi = SimInfo.multi(this)

        enableMaster = intent.getBooleanExtra(EXTRA_ENABLE_MASTER, false)
        val id = intent.getStringExtra(EXTRA_RULE_ID)
        editing = id?.let { prefs.rule(it) }
        // ویرایش قانون و ساخت قانونِ دوم فقط با اشتراک است (حذف آزاد است و در صفحه‌ی اصلی هم هست)
        if (!premium && (editing != null || prefs.rules().size >= Premium.FREE_MAX_RULES)) {
            // صفحه‌ی اصلی پنجره‌ی اشتراک را نشان می‌دهد؛ اینجا فقط راه را می‌بندیم
            finish()
            return
        }
        ruleId = editing?.id ?: java.util.UUID.randomUUID().toString()
        supportActionBar?.setTitle(if (editing == null) R.string.rule_new else R.string.rule_edit)

        // قانونی که قبلاً از امکانات پیشرفته استفاده می‌کند همیشه پیشرفته نمایش داده می‌شود
        val er = editing
        val needsAdv = er != null && (er.channelIds.isNotEmpty() || er.bodyMode != 0 || er.exclude.isNotEmpty() ||
            er.minLen > 0 || er.fromMin >= 0 || er.daysMask != 0 || er.requireExtract != 0 || er.priority != 0 ||
            er.stopAfter || er.recvSim != 0 || er.sendSim != 0)
        advancedUi = prefs.advancedMode || needsAdv

        setupSuggestions()
        fill(editing ?: Rule(id = ruleId, recvSim = if (!premium && multi) 1 else 0, template = Template.defaultFor(multi)))
        adv = RuleAdvanced(this, b.advHost, b.channelsHost, editing ?: Rule(id = ruleId), premium) { insertToken(it) }
        setupListeners()
        applyLocks()
        initialSnapshot = snapshot()
        b.root.post {
            val body = b.ruleBody
            animateIn((0 until body.childCount).map { body.getChildAt(it) }.filter { it.visibility == View.VISIBLE })
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = confirmLeave()
        })
    }

    override fun onResume() {
        super.onResume()
        if (!::b.isInitialized) return
        val now = Premium.isActive(this)
        if (now != premium) onPremiumChanged()
        refreshSuggestions()
    }

    override fun onPremiumChanged() {
        val was = premium
        premium = Premium.isActive(this)
        multi = SimInfo.multi(this)
        if (::adv.isInitialized && was != premium) adv = RuleAdvanced(this, b.advHost, b.channelsHost, editing ?: Rule(id = ruleId), premium) { insertToken(it) }
        applyLocks()
        // اشتراک وسط ویرایش تمام شد: ویرایش قانون و قانون‌های بیشتر از یکی بسته می‌شود
        if (!premium && (editing != null || prefs.rules().size >= Premium.FREE_MAX_RULES)) finish()
    }

    override fun onOptionalPermissionGranted() = refreshSuggestions()

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        android.R.id.home -> {
            confirmLeave()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private fun confirmDelete() {
        AppDialog.confirm(
            this, getString(R.string.rule_delete), getString(R.string.rule_delete_confirm),
            getString(R.string.rule_delete), dangerous = true
        ) {
            val wasOn = prefs.enabled
            if (prefs.deleteRule(ruleId)) {
                if (wasOn && !prefs.enabled) {
                    android.widget.Toast.makeText(this, R.string.auto_off_no_rules, android.widget.Toast.LENGTH_LONG).show()
                }
                finish()
            } else showErrors(R.string.error_title, listOf(getString(R.string.err_save_failed)))
        }
    }

    // ------------------------------------------------------------------ پر کردن فرم و شنونده‌ها

    private fun fill(r: Rule) {
        ruleEnabled = r.enabled || !premium
        b.nameInput.setText(r.name)
        b.switchRule.isChecked = ruleEnabled
        b.recvGroup.check(recvIds[r.recvSim.coerceIn(0, 2)])
        b.filterGroup.check(filterIds[if (r.allSenders || (!premium && !Premium.FREE_SPECIFIC_SENDERS)) 0 else 1])
        b.sendersInput.setText(r.senders.joinToString(", "))
        b.targetsInput.setText(r.targets.joinToString(", "))
        b.templateInput.setText(if (premium) r.template else Template.defaultFor(multi))
        b.sendGroup.check(sendIds[if (premium) r.sendSim.coerceIn(0, 2) else 0])
        renderEnabled()
        renderFilter()
        renderPreview()
    }

    private fun setupListeners() {
        b.switchRule.setOnCheckedChangeListener { _, checked ->
            ruleEnabled = checked
            renderEnabled()
        }
        b.filterGroup.setOnCheckedStateChangeListener { g, ids ->
            if (!premium && !reverting && !Premium.FREE_SPECIFIC_SENDERS && ids.firstOrNull() == b.filterListed.id) {
                revert(g, b.filterAll.id)
                showPremium(Feature.SENDERS)
            }
            renderFilter()
        }
        b.recvGroup.setOnCheckedStateChangeListener { g, ids ->
            val id = ids.firstOrNull()
            if (!premium && !reverting && multi && id != null && id != b.recvSim1.id) {
                revert(g, b.recvSim1.id)
                showPremium(Feature.SIM_RECV)
            }
        }
        b.sendGroup.setOnCheckedStateChangeListener { g, ids ->
            val id = ids.firstOrNull()
            if (!premium && !reverting && id != null && id != b.sendSame.id) {
                revert(g, b.sendSame.id)
                showPremium(Feature.SIM_SEND)
            }
        }

        // بخش‌های قفل: لمس = پنجره‌ی اشتراک (کلیک هم برای دسترس‌پذیری)
        lockView(b.nameInput, Feature.EDIT_RULE)
        lockView(b.switchRule, Feature.TOGGLE)
        lockView(b.templateInput, Feature.TEMPLATE)
        lockView(b.btnPickTargets, Feature.TARGETS)
        b.freeNote.setOnClickListener { showPremium(null) }

        // پاک شدن خطای هر فیلد با شروع ویرایش
        b.nameInput.doAfterTextChanged { b.nameLayout.error = null }
        b.sendersInput.doAfterTextChanged { b.sendersLayout.error = null }
        b.targetsInput.doAfterTextChanged { b.targetsLayout.error = null }
        b.templateInput.doAfterTextChanged {
            b.templateLayout.error = null
            renderPreview()
        }

        mapOf(
            b.varSender to "{sender}",
            b.varBody to "{body}",
            b.varSim to "{sim}",
            b.varTime to "{time}",
            b.varDate to "{date}"
        ).forEach { (chip, token) ->
            chip.setOnClickListener {
                if (premium) insertToken(token) else showPremium(Feature.TEMPLATE)
            }
        }
        b.btnResetTemplate.setOnClickListener { b.templateInput.setText(Template.defaultFor(multi)) }
        b.btnTestSend.setOnClickListener { sendTest() }

        b.btnPickTargets.setOnClickListener {
            if (premium) pickContact(forTargets = true) else showPremium(Feature.TARGETS)
        }
        b.btnPickContacts.setOnClickListener { pickContact(forTargets = false) }
        // فرستنده ممکن است فقط اسم داشته باشد (مثل DigiKala)؛ از فرستنده‌های دیده‌شده انتخاب می‌شود
        b.toggleRow.setOnClickListener { if (premium) b.switchRule.performClick() else showPremium(Feature.TOGGLE) }
        b.btnPickSms.setOnClickListener { pickSendersFromSms() }
        setupSmartVars()
        b.labelSmsTargets.text = lx("ارسال پیامک به این شماره‌ها")

        b.btnSave.setOnClickListener { save() }
        b.btnDelete.isVisible = editing != null
        b.btnDelete.setOnClickListener { confirmDelete() }
    }

    /** متغیرهای هوشمند کنار بقیه‌ی متغیرها در کارت قالب‌اند (فقط در حالت پیشرفته) */
    private fun setupSmartVars() {
        b.smartLabel.text = getString(R.string.label_vars) + " · " + lx("متغیرهای هوشمند قالب")
        mapOf(
            b.smartOtp to ("{otp}" to lx("کد تأیید")),
            b.smartAmount to ("{amount}" to lx("مبلغ")),
            b.smartBalance to ("{balance}" to lx("مانده")),
            b.smartType to ("{type}" to lx("واریز/برداشت")),
            b.smartCategory to ("{category}" to lx("دسته")),
            b.smartRule to ("{rule}" to lx("نام قانون"))
        ).forEach { (chip, p) ->
            chip.text = p.second
            chip.setOnClickListener { if (premium) insertToken(p.first) else showPremium(Feature.SMART) }
        }
    }

    private val senderLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            val list = r.data?.getStringArrayListExtra(SenderPickerActivity.EXTRA_RESULT) ?: return@registerForActivityResult
            b.sendersInput.setText(list.joinToString(", "))
            b.sendersInput.setSelection(b.sendersInput.length())
            refreshSuggestions()
        }

    /** انتخاب فرستنده از فرستنده‌های دیده‌شده (بدون دسترسی به صندوق پیامک) */
    private fun pickSendersFromSms() {
        senderLauncher.launch(
            Intent(this, SenderPickerActivity::class.java).putStringArrayListExtra(
                SenderPickerActivity.EXTRA_SELECTED,
                ArrayList(Forwarder.parseList(b.sendersInput.text?.toString().orEmpty()))
            )
        )
    }

    private fun revert(g: com.google.android.material.chip.ChipGroup, id: Int) {
        reverting = true
        g.check(id)
        reverting = false
    }

    /** روی دیدِ قفل، لمس پنجره‌ی اشتراک را باز می‌کند و ویرایش را نمی‌گذارد. */
    private fun lockView(v: View, feature: Feature) {
        v.setOnTouchListener { _, e ->
            if (premium) false
            else {
                if (e.action == MotionEvent.ACTION_UP) showPremium(feature)
                true
            }
        }
        v.setOnClickListener { if (!premium) showPremium(feature) }
    }

    private fun badge(v: View, show: Boolean) {
        // بعد از خرید اشتراک هیچ برچسب «ویژه» نشان داده نمی‌شود
        v.isVisible = show && !premium
    }

    /** حالت عادی: فقط فرستنده، مقصد و متن. حالت پیشرفته: سیم‌ها، کانال‌ها، فیلتر، زمان‌بندی و… */
    private var advancedUi = false

    private fun applyMode() {
        b.recvSection.isVisible = advancedUi
        b.sendCard.isVisible = true // «ارسال با» در حالت ساده هم هست
        b.smartBox.isVisible = advancedUi
        b.advHost.isVisible = advancedUi
    }

    /**
     * وضعیت قفل بخش‌ها را با وضعیت اشتراک هماهنگ می‌کند (دوباره‌صدازدن بی‌خطر است).
     * رایگان: نام خودکار، همیشه روشن، سیم ۱، فرستنده «همه»، یک شماره‌ی تایپی، قالب پیش‌فرض، ارسال با همان سیم.
     */
    private fun applyLocks() {
        val free = !premium
        b.freeNote.isVisible = free

        applyMode()
        // «ارسال با» مخصوص اشتراک است: برای رایگان کم‌رنگ و قفل (لمس = پنجره‌ی اشتراک)
        b.sendCard.alpha = if (free) 0.5f else 1f
        // گزینه‌های مخصوص اشتراک داخل چیپ‌ها هم کم‌رنگ می‌شوند
        b.filterListed.alpha = if (free && !Premium.FREE_SPECIFIC_SENDERS) 0.5f else 1f
        listOf(b.recvAll, b.recvSim2).forEach { it.alpha = if (free && multi) 0.5f else 1f }
        listOf(b.sendSim1, b.sendSim2).forEach { it.alpha = if (free) 0.5f else 1f }

        badge(b.badgeInfo, true)
        badge(b.badgeRecv, true)
        badge(b.badgeSenders, !Premium.FREE_SPECIFIC_SENDERS)
        badge(b.badgeTargets, true)
        badge(b.badgeTemplate, true)
        badge(b.badgeSend, true)

        // نام
        b.nameInput.isFocusable = !free
        b.nameInput.isFocusableInTouchMode = !free
        b.nameInput.isCursorVisible = !free
        b.nameLayout.hint = getString(if (free) R.string.hint_rule_name_auto else R.string.hint_rule_name)
        b.nameLayout.alpha = if (free) 0.5f else 1f

        // کلید روشن/خاموش
        if (free) {
            ruleEnabled = true
            b.switchRule.isChecked = true
        }
        b.switchRule.alpha = if (free) 0.5f else 1f

        // قالب
        b.templateInput.isFocusable = !free
        b.templateInput.isFocusableInTouchMode = !free
        b.templateInput.isCursorVisible = !free
        b.templateCard.alpha = if (free) 0.5f else 1f
        b.btnResetTemplate.isVisible = !free
        if (free) {
            val def = Template.defaultFor(multi)
            if (b.templateInput.text.toString() != def) b.templateInput.setText(def)
        }

        // مقصد: یک شماره‌ی تایپی؛ مخاطبین قفل
        b.btnPickTargets.alpha = if (free) 0.5f else 1f
        b.targetsLayout.setHelperText(getString(if (free) R.string.helper_targets_free else R.string.helper_targets))
        if (free) {
            b.targetsInput.setAdapter(null as SuggestAdapter?)
        } else {
            b.targetsInput.setAdapter(targetAdapter)
            refreshSuggestions()
        }

        // فرستنده: برای رایگان «همه»
        if (free && !Premium.FREE_SPECIFIC_SENDERS) b.filterGroup.check(b.filterAll.id)
        // سیم‌ها
        if (free && multi) {
            revert(b.recvGroup, b.recvSim1.id)
            revert(b.sendGroup, b.sendSame.id)
        }
        renderEnabled()
        renderFilter()
    }

    /** کلید این قانون فقط وقتی کار می‌کند که ارسال خودکار روشن باشد (یا با همین قانون روشن شود) */
    private fun switchUsable() = enableMaster || prefs.enabled

    /** وقتی قانون خاموش است، همه‌ی بخش‌های زیرمجموعه خاموش و کم‌رنگ می‌شوند. */
    private fun renderEnabled() {
        val usable = switchUsable()
        b.switchRule.isEnabled = usable || !premium
        b.ruleStatus.setText(
            when {
                !usable -> R.string.rule_status_master_off
                ruleEnabled -> R.string.rule_status_on
                else -> R.string.rule_status_off
            }
        )
        // وقتی ارسال خودکار خاموش است قانون همیشه غیرفعال است ولی باید قابل ویرایش بماند
        val bodyOn = ruleEnabled || !usable
        setTreeEnabled(b.ruleBody, bodyOn)
        b.ruleBody.alpha = if (bodyOn) 1f else 0.45f
    }

    private fun setTreeEnabled(v: View, on: Boolean) {
        v.isEnabled = on
        if (v is ViewGroup) for (i in 0 until v.childCount) setTreeEnabled(v.getChildAt(i), on)
    }

    private fun renderFilter() {
        val listed = b.filterGroup.checkedChipId == b.filterListed.id
        b.sendersLayout.isVisible = listed
        b.filterPickRow.isVisible = listed
    }

    private fun renderPreview() {
        val text = Template.render(
            b.templateInput.text?.toString().orEmpty(),
            getString(R.string.test_sender), getString(R.string.test_body), "1", System.currentTimeMillis()
        )
        b.previewText.text = text
        val (parts, chars) = Template.segments(text)
        b.previewMeta.text = getString(R.string.preview_meta, chars, parts)
    }

    private fun insertToken(token: String) {
        val et = b.templateInput
        val editable = et.text ?: return
        val start = maxOf(0, minOf(et.selectionStart, et.selectionEnd))
        val end = maxOf(0, maxOf(et.selectionStart, et.selectionEnd))
        editable.replace(start, end, token)
        et.requestFocus()
    }

    // ------------------------------------------------------------------ پیشنهاد و انتخاب

    private fun setupSuggestions() {
        targetAdapter = SuggestAdapter(this)
        b.targetsInput.setAdapter(targetAdapter)
        b.targetsInput.setTokenizer(SenderTokenizer())

        senderAdapter = SuggestAdapter(this)
        b.sendersInput.setAdapter(senderAdapter)
        b.sendersInput.setTokenizer(SenderTokenizer())
        refreshSuggestions()
    }

    /** پیشنهاد خودکار از دفترچه‌ی محلی برنامه (مخاطب‌های انتخاب‌شده، فرستنده‌های دیده‌شده، قانون‌های قبلی) */
    private fun refreshSuggestions() {
        if (!::senderAdapter.isInitialized) return
        fun merged(numbersOnly: Boolean): List<Sources.Entry> {
            val inbox = Sources.cached(Sources.Kind.SMS).filter { !numbersOnly || Forwarder.isNumericLike(it.value) }
            return (SeenSenders.suggestions(this, numbersOnly) + inbox)
                .distinctBy { Forwarder.key(it.value) }
        }
        senderAdapter.setData(merged(false))
        targetAdapter.setData(merged(true))
        // اگر اجازه‌ی خواندن پیامک داده شده، فرستنده‌های صندوق هم پیشنهاد می‌شوند (فقط یک بار در هر نمایش)
        if (Sources.has(this, Sources.Kind.SMS) && Sources.cached(Sources.Kind.SMS).isEmpty()) {
            Sources.load(this, Sources.Kind.SMS, force = false) { list ->
                if (list.isNotEmpty() && !isFinishing && !isDestroyed) refreshSuggestions()
            }
        }
    }

    private var pickingTargets = false

    private val contactLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            val uri = r.data?.data ?: return@registerForActivityResult
            try {
                contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME), null, null, null)?.use { cur ->
                    if (cur.moveToFirst()) {
                        val num = cur.getString(0).orEmpty().replace(" ", "").replace("-", "")
                        // فقط همین مخاطبِ انتخاب‌شده (نام + شماره) برای پیشنهاد و قانون‌های بعدی نگه داشته می‌شود
                        if (num.isNotBlank()) { SeenSenders.remember(this, num, cur.getString(1).orEmpty()); refreshSuggestions() }
                        val input = if (pickingTargets) b.targetsInput else b.sendersInput
                        val old = Forwarder.parseList(input.text?.toString().orEmpty())
                        if (num.isNotBlank() && old.none { Forwarder.same(it, num) }) {
                            input.setText((old + num).joinToString(", "))
                            input.setSelection(input.length())
                        }
                    }
                }
            } catch (e: Exception) {
                snack(R.string.pick_contact_failed)
            }
        }

    /** انتخاب شماره با انتخابگر خود سیستم؛ بدون نیاز به دسترسی مخاطبین */
    private fun pickContact(forTargets: Boolean) {
        pickingTargets = forTargets
        try {
            contactLauncher.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
        } catch (e: Exception) {
            snack(R.string.pick_contact_failed)
        }
    }

    // ------------------------------------------------------------------ خواندن و اعتبارسنجی

    /** وضعیت خام فرم، برای تشخیص تغییرات ذخیره‌نشده */
    private fun snapshot(): String = listOf(
        b.nameInput.text.toString(), ruleEnabled, b.recvGroup.checkedChipId, b.filterGroup.checkedChipId,
        b.sendersInput.text.toString(), b.targetsInput.text.toString(),
        b.templateInput.text.toString(), b.sendGroup.checkedChipId, if (::adv.isInitialized) adv.snapshot() else ""
    ).joinToString("\u0001")

    /** فرم را می‌خواند و همه‌ی خطاها را (نه فقط اولین خطا) جمع می‌کند. */
    private fun parse(): Parsed {
        val errors = LinkedHashMap<Field, MutableList<String>>()
        fun err(f: Field, msg: String) = errors.getOrPut(f) { ArrayList() }.add(msg)

        val name = if (premium) b.nameInput.text.toString().trim() else ""

        // فرستنده‌ها
        val allSenders = b.filterGroup.checkedChipId != b.filterListed.id
        val senders = Forwarder.parseList(b.sendersInput.text.toString())
            .distinctBy { Forwarder.key(it) }
        if (!allSenders && senders.isEmpty()) err(Field.SENDERS, getString(R.string.err_senders_empty))

        // مقصدها: هر شماره جدا بررسی می‌شود
        val rawTargets = Forwarder.parseList(b.targetsInput.text.toString())
        val targets = ArrayList<String>()
        if (rawTargets.isEmpty() && !adv.hasChannels()) err(Field.TARGETS, getString(R.string.err_targets_empty))
        if (!premium && rawTargets.size > Premium.FREE_MAX_TARGETS) err(Field.TARGETS, getString(R.string.err_targets_free_one))
        rawTargets.forEach { raw ->
            val n = Forwarder.normalizeTarget(raw)
            when {
                !Forwarder.isValidTarget(n) -> err(Field.TARGETS, getString(R.string.err_target_invalid, bidi(raw)))
                targets.any { Forwarder.same(it, n) } -> err(Field.TARGETS, getString(R.string.err_target_dup, bidi(raw)))
                else -> targets.add(n)
            }
        }
        if (!allSenders) {
            targets.forEach { t ->
                if (senders.any { Forwarder.same(it, t) }) {
                    err(Field.TARGETS, getString(R.string.err_target_is_sender, bidi(t)))
                }
            }
        }

        // قالب
        val template = b.templateInput.text.toString()
        val known = Template.ALL_TOKENS.toSet()
        Regex("\\{[^{}]*\\}").findAll(template).map { it.value }.distinct().forEach {
            if (it !in known) err(Field.TEMPLATE, getString(R.string.err_template_unknown, it))
        }
        if (template.isBlank()) err(Field.TEMPLATE, getString(R.string.err_template_empty))
        else if (!template.contains("{body}")) err(Field.TEMPLATE, getString(R.string.err_template_no_body))

        // بخش سیم نشان داده نشده (گوشی تک‌سیم): مقدار قبلی دست‌نخورده می‌ماند
        val recvSim = if (b.recvSection.isVisible) recvIds.indexOf(b.recvGroup.checkedChipId).coerceAtLeast(0)
        else editing?.recvSim ?: 0
        val sendSim = if (b.sendCard.isVisible) sendIds.indexOf(b.sendGroup.checkedChipId).coerceAtLeast(0)
        else editing?.sendSim ?: 0
        val rule = Rule(
            id = ruleId, name = name, enabled = ruleEnabled || !premium,
            recvSim = recvSim,
            allSenders = allSenders, senders = senders, targets = targets,
            sendSim = sendSim,
            template = template
        ).let { adv.apply(it) }
        adv.errors().forEach { err(Field.ADV, it) }
        if (premium && rule.smsBackup && (rule.targets.isEmpty() || rule.channelIds.isEmpty())) {
            err(Field.TARGETS, lx("برای «پیامک پشتیبان» دست‌کم یک شماره و یک کانال انتخاب کنید."))
        }
        return Parsed(rule, errors)
    }

    /** خطاها را زیر هر فیلد و همه را با هم در یک پنجره نشان می‌دهد. */
    private fun showFieldErrors(p: Parsed, only: Set<Field>? = null) {
        fun set(f: Field, layout: com.google.android.material.textfield.TextInputLayout) {
            val m = if (only == null || f in only) p.errors[f] else null
            layout.error = m?.joinToString("\n")
        }
        set(Field.NAME, b.nameLayout)
        set(Field.SENDERS, b.sendersLayout)
        set(Field.TARGETS, b.targetsLayout)
        set(Field.TEMPLATE, b.templateLayout)
        val sections = linkedMapOf(
            Field.NAME to R.string.section_info, Field.SENDERS to R.string.section_which,
            Field.TARGETS to R.string.section_targets, Field.TEMPLATE to R.string.section_template,
            Field.ADV to R.string.section_advanced
        )
        val lines = ArrayList<String>()
        p.errors.forEach { (f, msgs) ->
            if (only == null || f in only) msgs.forEach { lines += getString(R.string.err_in_section, getString(sections.getValue(f)), it) }
        }
        showErrors(R.string.error_title, lines)
    }

    // ------------------------------------------------------------------ عملیات

    private fun save() {
        val parsed = try {
            parse()
        } catch (e: Exception) {
            showErrors(R.string.error_title, listOf(getString(R.string.err_unexpected, e.message ?: e.javaClass.simpleName)))
            return
        }
        if (parsed.all.isNotEmpty()) {
            showFieldErrors(parsed)
            return
        }
        if (!premium) {
            // دفاع دوم: هر چیزی که از امکانات ویژه باشد ذخیره نمی‌شود
            val used = Premium.uses(parsed.rule, multi)
            if (used.isNotEmpty()) {
                showPremium(featureOf(used.first()))
                return
            }
        }
        if (enableMaster && !ruleEnabled) {
            showErrors(R.string.error_title, listOf(getString(R.string.err_first_rule_enabled)))
            return
        }
        try {
            parsed.rule.senders.forEach { SeenSenders.remember(this, it) }
            parsed.rule.targets.forEach { SeenSenders.remember(this, it) }
            val existing = prefs.rules()
            val wasOn = prefs.enabled
            var rule = parsed.rule
            // وقتی ارسال خودکار خاموش است هیچ قانونی فعال نمی‌ماند (مگر قانون اولی که آن را روشن می‌کند)
            if (!enableMaster && !wasOn) rule = rule.copy(enabled = false)
            if (rule.name.isBlank()) {
                // نام خالی: همان نام پیش‌فرضِ شماره‌دار ذخیره می‌شود
                val index = existing.indexOfFirst { it.id == rule.id }.let { if (it >= 0) it else existing.size }
                rule = rule.copy(name = getString(R.string.rule_default_name, index + 1))
            }
            if (!prefs.upsertRule(rule, enableMaster)) {
                showErrors(R.string.error_title, listOf(getString(R.string.err_save_failed)))
                return
            }
            if (wasOn && !prefs.enabled) {
                android.widget.Toast.makeText(this, R.string.auto_off_no_rules, android.widget.Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            showErrors(R.string.error_title, listOf(getString(R.string.err_unexpected, e.message ?: e.javaClass.simpleName)))
            return
        }
        initialSnapshot = snapshot()
        android.widget.Toast.makeText(this, R.string.rule_saved, android.widget.Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun featureOf(u: Use): Feature = when (u) {
        Use.SIM_RECV -> Feature.SIM_RECV
        Use.SIM_SEND -> Feature.SIM_SEND
        Use.SENDERS -> Feature.SENDERS
        Use.MULTI_TARGET -> Feature.TARGETS
        Use.TEMPLATE -> Feature.TEMPLATE
        Use.EXTRA_RULE -> Feature.MULTI_RULE
        Use.CHANNEL -> Feature.CHANNELS
        Use.ADV_FILTER -> Feature.ADV_FILTER
        Use.SCHEDULE -> Feature.SCHEDULE
        Use.NOTIF_SRC -> Feature.NOTIF_SRC
    }

    private fun sendTest() {
        val parsed = parse()
        // برای ارسال آزمایشی فقط مقصدها (شماره/کانال) و قالب لازم است
        val relevant = setOf(Field.TARGETS, Field.TEMPLATE)
        if (parsed.errors.any { it.key in relevant }) {
            showFieldErrors(parsed, relevant)
            return
        }
        val rule = parsed.rule
        val name = rule.name.ifBlank { getString(R.string.rule_default_name, 1) }
        val channels = adv.selectedChannels()
        if (channels.isNotEmpty()) testChannels(rule, name, channels)
        if (rule.targets.isNotEmpty()) {
            withSmsPermissions {
                val n = Forwarder.forward(
                    this, rule, name, getString(R.string.test_sender), getString(R.string.test_body),
                    subId = -1, slot = 0, test = true
                )
                if (n > 0) {
                    if (channels.isEmpty()) snack(R.string.test_done)
                } else showErrors(R.string.error_title, listOf(getString(R.string.err_test_failed)))
            }
        }
    }

    /** پیام آزمایشی با همین قالب به کانال‌های انتخاب‌شده می‌رود و نتیجه‌ی هر کانال نشان داده می‌شود. */
    private fun testChannels(rule: Rule, name: String, channels: List<Channel>) {
        val sender = getString(R.string.test_sender)
        val body = getString(R.string.test_body)
        val text = try {
            Forwarder.renderText(this, rule, sender, body, -1, Template.extras(SmsParser.parse(body), name))
        } catch (e: Exception) {
            body
        }
        val msg = OutMessage(text, sender, body, "1", System.currentTimeMillis(), name)
        snack(lx("در حال ارسال آزمایشی به کانال‌ها…"))
        val app = applicationContext
        val record = Delivery.message(app, getString(R.string.log_test), msg.time, body, -1)
        val legs = channels.map { ch ->
            val leg = Delivery.leg(app, record, false, ch.name.ifBlank { ch.type.title }, name, Delivery.SENDING)
            Delivery.info(app, leg, lx("اینترنت · {0} «{1}»", ch.type.title, ch.name), text)
            leg
        }
        Thread {
            val results = channels.mapIndexed { i, ch ->
                val r = ChannelSender.send(ch, msg)
                Delivery.set(app, legs[i], if (r.ok) Delivery.SENT else Delivery.FAILED, if (r.ok) "" else r.error)
                ch to r
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val bad = results.filter { !it.second.ok }
                if (bad.isEmpty()) snack(lx("✅ پیام آزمایشی به کانال‌ها رسید."))
                else showErrors(R.string.error_title, bad.map { (ch, r) -> (ch.name.ifBlank { ch.type.title }) + " (" + ch.type.title + "): " + r.error })
            }
        }.start()
    }

    private fun confirmLeave() {
        if (snapshot() == initialSnapshot) {
            finish()
            return
        }
        AppDialog(this).icon(R.drawable.ic_warning)
            .title(R.string.unsaved_title)
            .message(R.string.unsaved_msg)
            .positive(R.string.unsaved_discard) { finish() }
            .negative(R.string.unsaved_keep)
            .destructive()
            .show()
    }

    companion object {
        const val EXTRA_RULE_ID = "rule_id"
        const val EXTRA_ENABLE_MASTER = "enable_master"
    }
}
