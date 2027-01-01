package ir.smsforward

import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import ir.smsforward.databinding.ActivityAboutBinding
import ir.smsforward.databinding.ItemCompareRowBinding

/** «درباره‌ی برنامه»: معرفی، مقایسه‌ی رایگان و ویژه، طرح‌ها و حریم خصوصی. */
class AboutActivity : BaseActivity() {

    private lateinit var b: ActivityAboutBinding
    override val rootView: View get() = b.root

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(b.root)
        setSupportActionBar(b.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        applyEdgeToEdge(b.root, b.topBar, b.scroll)

        val ver = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
        b.versionText.text = getString(R.string.about_version, Fa.digits(ver))

        Compare.rows(this).forEach { r ->
            val v = ItemCompareRowBinding.inflate(LayoutInflater.from(this), b.compareList, false)
            v.cmpTitle.text = r.title
            v.cmpFree.text = r.free
            v.cmpPremium.text = r.prem
            v.cmpCrown.visibility = if (r.crown) View.VISIBLE else View.INVISIBLE
            b.compareList.addView(v.root)
        }

        renderPlans()
        LicenseManager.refreshPlans(this) { if (!isFinishing && !isDestroyed) renderPlans() }
        b.btnSub.setOnClickListener {
            startActivity(android.content.Intent(this, SubscriptionActivity::class.java))
        }
        b.btnPrivacy.setOnClickListener { showPrivacy() }
    }

    /** فهرست طرح‌ها دقیقاً از روی تعریف آن‌ها در کافه‌بازار (عنوان، مبلغ، مدت، توضیح) */
    private fun renderPlans() {
        val lines = Plan.values().joinToString("\n") { p ->
            val i = p.info(this)
            val sb = StringBuilder("• ").append(i.title).append(" · ").append(p.duration(this))
            sb.toString()
        }
        b.plansText.text = getString(R.string.about_plans, lines)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
