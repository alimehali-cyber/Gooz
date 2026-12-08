package ir.ananas.app

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import ir.ananas.data.AnanasDatabase
import ir.ananas.data.SaveLoadResult
import ir.ananas.engine.SimulationEngine
import ir.ananas.model.*
import ir.ananas.text.Fa
import java.security.SecureRandom
import java.util.UUID
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private enum class Screen { YEAR, PROFILE, FAMILY, LEDGER, SETTINGS, ABOUT, EULOGY, CREATE }

    private val db by lazy { AnanasDatabase(this) }
    private val preferences by lazy { getSharedPreferences("ananas-local", MODE_PRIVATE) }
    private var content: GameContent? = null
    private var state: GameState? = null
    private var screen = Screen.YEAR
    private var resolutionResult: YearResult? = null
    private var pendingYear: PendingYear? = null
    private var familyMode = false
    private var textScale = 1.0f
    private var contentError = false
    private var isLoading = true
    private var mismatchVersion: String? = null
    private var backupBusy = false
    private var creationStep = 0
    private var newLife = false
    private var characterName = ""
    private var selectedSex = Sex.FEMALE
    private var selectedCity = CityTier.TEHRAN
    private var selectedFamily = FamilyBand.MIDDLE
    private var selectedTrait = Trait.HARD_WORKING
    private var fontRegular: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    private var fontSemiBold: Typeface = Typeface.create("sans-serif", Typeface.BOLD)
    private var fontExtraBold: Typeface = Typeface.create("sans-serif", Typeface.BOLD)

    private lateinit var page: LinearLayout
    private lateinit var outer: LinearLayout
    private var activeContainer: LinearLayout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = color(R.color.ananas_paper)
        window.navigationBarColor = color(R.color.ananas_paper)
        val nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        window.decorView.systemUiVisibility = if (nightMode) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        familyMode = preferences.getBoolean("family_mode", false)
        textScale = preferences.getFloat("text_scale", 1.0f)
        renderLoadingSkeleton()
        val firstFrameGate = object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                outer.viewTreeObserver.removeOnPreDrawListener(this)
                startBootstrap()
                return true
            }
        }
        outer.viewTreeObserver.addOnPreDrawListener(firstFrameGate)
    }

    @Deprecated("Deprecated by Android in favor of Activity Result APIs, retained for API 24 support")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            REQUEST_EXPORT_BACKUP -> exportBackup(uri)
            REQUEST_IMPORT_BACKUP -> confirmBackupImport(uri)
        }
    }

    private fun showBackupProgress(): Dialog? {
        if (backupBusy) return null
        backupBusy = true
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(18))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        row.addView(ProgressBar(this), LinearLayout.LayoutParams(dp(28), dp(28)))
        val label = text(getString(R.string.backup_working), 14f, color(R.color.ananas_ink))
        row.addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(16)
        })
        return android.app.AlertDialog.Builder(this).setView(row).setCancelable(false).create().also { it.show() }
    }

    private fun exportBackup(uri: Uri) {
        val progress = showBackupProgress() ?: return
        Thread({
            val success = runCatching {
                val output = contentResolver.openOutputStream(uri, "w") ?: error("Could not open destination")
                output.use { db.exportBackup(it) }
                true
            }.getOrDefault(false)
            runOnUiThread {
                progress.dismiss()
                backupBusy = false
                Toast.makeText(this, getString(if (success) R.string.backup_exported else R.string.backup_export_failed), Toast.LENGTH_LONG).show()
            }
        }, "ananas-backup-export").start()
    }

    private fun confirmBackupImport(uri: Uri) {
        android.app.AlertDialog.Builder(this)
            .setTitle(R.string.backup_import_confirm_title)
            .setMessage(R.string.backup_import_confirm_body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.backup_import) { _, _ -> importBackup(uri) }
            .show()
    }

    private fun importBackup(uri: Uri) {
        val expectedVersion = content?.version ?: return
        val progress = showBackupProgress() ?: return
        Thread({
            val result = runCatching {
                val input = contentResolver.openInputStream(uri) ?: error("Could not open backup")
                db.importBackup(input, expectedVersion)
            }.getOrNull()
            runOnUiThread {
                progress.dismiss()
                backupBusy = false
                when (result) {
                    is SaveLoadResult.Ready -> {
                        state = result.state
                        pendingYear = null
                        resolutionResult = null
                        mismatchVersion = null
                        screen = if (result.state.profile.alive) Screen.YEAR else Screen.EULOGY
                        render()
                        Toast.makeText(this, getString(R.string.backup_imported), Toast.LENGTH_LONG).show()
                    }
                    is SaveLoadResult.ContentMismatch -> Toast.makeText(this, getString(R.string.backup_incompatible), Toast.LENGTH_LONG).show()
                    else -> Toast.makeText(this, getString(R.string.backup_import_failed), Toast.LENGTH_LONG).show()
                }
            }
        }, "ananas-backup-import").start()
    }

    private fun chooseBackupExport() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = BACKUP_MIME_TYPE
            putExtra(Intent.EXTRA_TITLE, "ananas-save.ananas")
        }
        startActivityForResult(intent, REQUEST_EXPORT_BACKUP)
    }

    private fun chooseBackupImport() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(BACKUP_MIME_TYPE, "application/zip", "application/octet-stream"))
        }
        startActivityForResult(intent, REQUEST_IMPORT_BACKUP)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (screen != Screen.YEAR && screen != Screen.CREATE && mismatchVersion == null) {
            screen = if (state?.profile?.alive == false) Screen.EULOGY else Screen.YEAR
            resolutionResult = null
            render()
            return
        }
        if (screen == Screen.CREATE && newLife) {
            screen = Screen.EULOGY
            newLife = false
            render()
            return
        }
        if (screen == Screen.YEAR && state?.introStage?.let { it in 0..2 } == true) return
        super.onBackPressed()
    }

    private fun startBootstrap() {
        Thread({
            try {
                loadTypography()
                val loadedContent = GameContent.load(applicationContext)
                content = loadedContent
                when (val loaded = db.load(loadedContent.version)) {
                    SaveLoadResult.Missing -> Unit
                    is SaveLoadResult.Ready -> state = loaded.state
                    is SaveLoadResult.ContentMismatch -> mismatchVersion = loaded.savedVersion
                    SaveLoadResult.ImportFailed -> contentError = true
                }
            } catch (error: Exception) {
                android.util.Log.e("Ananas", "content bootstrap failed; save untouched", error)
                contentError = true
            }
            isLoading = false
            runOnUiThread { render() }
        }, "ananas-local-bootstrap").start()
    }

    private fun loadTypography() {
        fontRegular = runCatching { Typeface.createFromAsset(assets, "fonts/Vazirmatn-Regular.ttf") }.getOrDefault(fontRegular)
        fontSemiBold = runCatching { Typeface.createFromAsset(assets, "fonts/Vazirmatn-SemiBold.ttf") }.getOrDefault(fontSemiBold)
        fontExtraBold = runCatching { Typeface.createFromAsset(assets, "fonts/Vazirmatn-ExtraBold.ttf") }.getOrDefault(fontSemiBold)
    }

    private fun renderLoadingSkeleton() {
        renderShell(R.string.app_name, showAction = false) {
            addEyebrow(getString(R.string.offline_badge))
            addTitle(getString(R.string.app_name), 28f)
            skeletonBlock(76)
            addSpace(14)
            skeletonBlock(150)
            addSpace(12)
            skeletonBlock(54)
            addSpace(8)
            skeletonBlock(54)
        }
    }

    private fun skeletonBlock(height: Int) {
        val block = View(this).apply { background = squircle(color(R.color.ananas_line)) }
        page.addView(block, marginParams(bottom = 8, height = height))
    }

    private fun render() {
        if (isLoading) { renderLoadingSkeleton(); return }
        if (contentError) {
            renderShell(R.string.error_title, showAction = false) {
                showText(getString(R.string.error_content), 16f, muted = true)
                addSpace(16)
                addBody(getString(R.string.error_retry), primary = true) {
                    contentError = false
                    isLoading = true
                    render()
                    startBootstrap()
                }
            }
            return
        }
        if (mismatchVersion != null) { renderShell(R.string.content_mismatch_title) { renderMismatch() }; return }
        if (state == null) { screen = Screen.CREATE; renderShell(R.string.app_name, showAction = false) { renderCreation() }; return }
        if (state?.profile?.alive == false && resolutionResult?.died != true && screen != Screen.LEDGER && screen != Screen.ABOUT && screen != Screen.SETTINGS && screen != Screen.CREATE && screen != Screen.EULOGY) {
            screen = Screen.EULOGY
        }
        val title = when (screen) {
            Screen.YEAR -> R.string.app_name
            Screen.PROFILE -> R.string.profile_title
            Screen.FAMILY -> R.string.family_title
            Screen.LEDGER -> R.string.ledger_title
            Screen.SETTINGS -> R.string.settings_title
            Screen.ABOUT -> R.string.about_title
            Screen.EULOGY -> R.string.eulogy_title
            Screen.CREATE -> R.string.create_title
        }
        renderShell(title) {
            when (screen) {
                Screen.YEAR -> renderYear()
                Screen.PROFILE -> renderProfile()
                Screen.FAMILY -> renderFamily()
                Screen.LEDGER -> renderLedger()
                Screen.SETTINGS -> renderSettings()
                Screen.ABOUT -> renderAbout()
                Screen.EULOGY -> renderEulogy()
                Screen.CREATE -> renderCreation()
            }
        }
    }

    private fun renderMismatch() {
        showText(getString(R.string.content_mismatch_body), 16f, muted = true)
        addSpace(8)
        mismatchVersion?.let { showText(it, 13f, muted = true) }
        addSpace(8)
        showText(getString(R.string.mismatch_hint), 13f, muted = true)
        addSpace(16)
        addBody(getString(R.string.mismatch_export), primary = true) { chooseBackupExport() }
        addBody(getString(R.string.mismatch_restore), primary = false) { chooseBackupImport() }
        addSpace(6)
        addBody(getString(R.string.mismatch_reset), primary = false) { confirmDeleteData() }
    }

    private fun confirmDeleteData() {
        android.app.AlertDialog.Builder(this)
            .setTitle(R.string.delete_confirm_title)
            .setMessage(R.string.delete_confirm_body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete_data) { _, _ -> deleteAllLocalData() }
            .show()
    }

    private fun deleteAllLocalData() {
        val deleted = runCatching { db.deleteAllLocalData() }.isSuccess
        if (deleted) {
            preferences.edit().clear().apply()
            familyMode = false
            textScale = 1.0f
            state = null
            resolutionResult = null
            newLife = false
            creationStep = 0
            mismatchVersion = null
            screen = Screen.CREATE
            Toast.makeText(this, getString(R.string.delete_done), Toast.LENGTH_SHORT).show()
            render()
        } else {
            Toast.makeText(this, getString(R.string.delete_failed), Toast.LENGTH_LONG).show()
        }
    }

    private fun renderShell(titleId: Int, showAction: Boolean = true, contentBlock: () -> Unit) {
        outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(color(R.color.ananas_paper))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(7), dp(16), dp(7))
            setBackgroundColor(color(R.color.ananas_paper))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val titleColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        val current = state
        val headerTitle = if (screen == Screen.YEAR && current != null)
            getString(R.string.year_age, Fa.digits(current.currentYear.toLong()), Fa.age(current.age))
        else getString(titleId)
        val title = text(headerTitle, 17f, color(R.color.ananas_ink), bold = true).apply { maxLines = 1 }
        titleColumn.addView(title)
        header.addView(titleColumn)
        if (showAction && state != null && resolutionResult == null && screen != Screen.EULOGY && screen != Screen.CREATE) {
            val label = if (screen == Screen.YEAR) getString(R.string.nav_life) else getString(R.string.back_to_year)
            header.addView(button(label, primary = false, compact = true) {
                screen = if (screen == Screen.YEAR) Screen.PROFILE else if (state?.profile?.alive == false) Screen.EULOGY else Screen.YEAR
                resolutionResult = null
                render()
            })
        }
        outer.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)))
        val separator = View(this).apply { setBackgroundColor(color(R.color.ananas_line)) }
        outer.addView(separator, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(32))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        scroll.addView(page, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        outer.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(outer)
        if (Build.VERSION.SDK_INT >= 35) {
            outer.setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                view.setPadding(0, bars.top, 0, bars.bottom)
                insets
            }
            outer.requestApplyInsets()
        }
        contentBlock()
    }

    private fun renderCreation() {
        val strings = content
        if (strings == null) {
            showText(getString(R.string.error_content), 16f, muted = true)
            return
        }
        if (creationStep == 0) {
            addSpace(16)
            addEyebrow(getString(R.string.offline_badge))
            addTitle(getString(R.string.create_title), 30f)
            showText(getString(R.string.create_intro), 16f, muted = true)
            addSpace(24)
        }
        val titleId = when (creationStep) {
            0 -> R.string.step_sex_title
            1 -> R.string.step_city_title
            2 -> R.string.step_family_title
            else -> R.string.step_trait_title
        }
        addSection(getString(R.string.step_progress, Fa.digits((creationStep + 1).toLong())))
        addTitle(getString(titleId), 23f)
        when (creationStep) {
            0 -> listOf(
                Option(getString(R.string.sex_female), "", Sex.FEMALE),
                Option(getString(R.string.sex_male), "", Sex.MALE),
            ).forEach { option -> optionCard(option.label, option.description) { selectedSex = option.value as Sex; creationStep++; render() } }
            1 -> listOf(
                Option(getString(R.string.city_tehran), getString(R.string.city_note), CityTier.TEHRAN),
                Option(getString(R.string.city_large), getString(R.string.city_note), CityTier.LARGE_CITY),
                Option(getString(R.string.city_small), getString(R.string.city_note), CityTier.SMALL_CITY),
                Option(getString(R.string.city_rural), getString(R.string.city_note), CityTier.RURAL),
            ).forEach { option -> optionCard(option.label, option.description) { selectedCity = option.value as CityTier; creationStep++; render() } }
            2 -> listOf(
                Option(getString(R.string.band_low), getString(R.string.family_note), FamilyBand.LOW),
                Option(getString(R.string.band_middle), getString(R.string.family_note), FamilyBand.MIDDLE),
                Option(getString(R.string.band_high), getString(R.string.family_note), FamilyBand.HIGH),
            ).forEach { option -> optionCard(option.label, option.description) { selectedFamily = option.value as FamilyBand; creationStep++; render() } }
            else -> {
                val nameField = EditText(this).apply {
                    hint = getString(R.string.create_name_hint)
                    setText(characterName)
                    setTextColor(color(R.color.ananas_ink))
                    setHintTextColor(color(R.color.ananas_muted))
                    textSize = 16f * textScale
                    typeface = fontRegular
                    gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
                    textDirection = View.TEXT_DIRECTION_RTL
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    setPadding(dp(15), dp(12), dp(15), dp(12))
                    background = squircle(color(R.color.ananas_surface), color(R.color.ananas_line))
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { characterName = s?.toString().orEmpty() }
                        override fun afterTextChanged(s: Editable?) = Unit
                    })
                }
                page.addView(nameField, marginParams(bottom = 12, height = 56))
                listOf(
                    Option(getString(R.string.trait_hardworking), getString(R.string.trait_note), Trait.HARD_WORKING),
                    Option(getString(R.string.trait_bold), getString(R.string.trait_note), Trait.BOLD),
                    Option(getString(R.string.trait_curious), getString(R.string.trait_note), Trait.CURIOUS),
                ).forEach { option -> optionCard(option.label, option.description) { selectedTrait = option.value as Trait; createCharacter() } }
            }
        }
    }

    private data class Option(val label: String, val description: String, val value: Any)

    private fun createCharacter() {
        val oldLife = state
        val name = characterName.trim().ifBlank { getString(R.string.default_character_name) }.take(30)
        // The lineage shares one surname; life one derives it from the family, later lives inherit it.
        // The lineage shares one surname; life one draws one from the table, later lives inherit it.
        val gameContent = content
        val surnames = gameContent?.nameTable("surnames").orEmpty()
        val inheritedSurname = if (newLife) oldLife?.profile?.familySurname?.takeUnless { it.isBlank() } else null
        val familySurname = inheritedSurname
            ?: surnames.getOrNull(SecureRandom().nextInt(surnames.size.coerceAtLeast(1)))
            ?: ""
        val profile = CharacterProfile(
            name = name, sex = selectedSex, cityTier = selectedCity, familyBand = selectedFamily,
            startingTrait = selectedTrait, birthYear = 1405, lifeIndex = if (newLife) (oldLife?.profile?.lifeIndex ?: 0) + 1 else 1,
            familySurname = familySurname,
        )
        val cash = when (selectedFamily) { FamilyBand.LOW -> 250; FamilyBand.MIDDLE -> 800; FamilyBand.HIGH -> 1_500 }
        val education = when (selectedFamily) { FamilyBand.LOW -> 35; FamilyBand.MIDDLE -> 48; FamilyBand.HIGH -> 62 }
        val citySchool = when (selectedCity) { CityTier.TEHRAN -> 66; CityTier.LARGE_CITY -> 58; CityTier.SMALL_CITY -> 48; CityTier.RURAL -> 40 }
        val qualities = mutableMapOf(
            Quality.HEALTH to 78, Quality.ENERGY to 72, Quality.MOOD to 58, Quality.EDUCATION to education,
            Quality.INTELLIGENCE to 50, Quality.REPUTATION to 0, Quality.FAMILY_OPINION to 15,
            Quality.MONEY to cash, Quality.DEBT to 0,
            Quality.STUDENT to 1, Quality.EMPLOYED to 0, Quality.SERVING to 0, Quality.SERVICE_YEARS to 0,
            Quality.FLAG_STUDIED to 0, Quality.FLAG_PLAYED_OUTSIDE to 0,
        )
        when (selectedTrait) {
            Trait.HARD_WORKING -> qualities[Quality.EDUCATION] = education + 3
            Trait.BOLD -> qualities[Quality.MOOD] = 62
            Trait.CURIOUS -> qualities[Quality.INTELLIGENCE] = 56
            else -> Unit
        }
        val world = WorldState(year = 1405, eraId = "e5", schoolQuality = citySchool, roadRisk = if (selectedCity == CityTier.RURAL) 13 else 10)
        // PDF D06: the birth-time household (mother, father, drawn siblings) is generated by the
        // engine from the life's deterministic salt — replay rebuilds the same family.
        val livingSalt = randomSalt()
        val seedState = GameState(
            saveId = UUID.randomUUID().toString(), rngSalt = livingSalt, profile = profile, age = 0, introStage = 0,
            currentYear = 1405, qualities = qualities, world = world,
            contentVersion = content?.version ?: "unavailable",
        )
        val family = simulationEngine(gameContent ?: return).initialFamily(seedState).ifEmpty {
            listOf(
                Npc(id = 1, role = "mother", name = getString(R.string.npc_mother), sex = Sex.FEMALE, birthYear = 1373, opinion = 10, health = 82, city = selectedCity, incomeBand = selectedFamily, lastUpdatedYear = 1405),
                Npc(id = 2, role = "father", name = getString(R.string.npc_father), sex = Sex.MALE, birthYear = 1371, opinion = 12, health = 80, city = selectedCity, incomeBand = selectedFamily, lastUpdatedYear = 1405),
            )
        }
        val created = seedState.copy(npcs = family)
        try {
            if (newLife) db.startNextLife(created) else db.createSave(created)
            state = created
            newLife = false
            screen = Screen.YEAR
            LocalOnlyTelemetry.record("life_created", mapOf("era_start" to created.world.year))
            render()
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.error_content), Toast.LENGTH_LONG).show()
        }
    }

    private fun renderYear() {
        val current = state ?: return
        val result = resolutionResult
        if (result != null && !result.died) {
            renderResolution(result)
            return
        }
        if (current.introStage in 0..2) {
            renderIntro(current)
            return
        }
        addSpace(4)
        addEyebrow(getString(R.string.section_this_year))
        val summary = if (current.introStage == 3) getString(R.string.intro_school_echo) else when {
            current.age < 12 -> getString(R.string.summary_school)
            current.age < 18 -> getString(R.string.intro_school_echo)
            else -> getString(R.string.status_alive)
        }
        card(spatial = true) {
            showText(summary, 15f, color(R.color.ananas_ink))
            addSpace(8)
            showText(getString(R.string.year_summary_delta, Fa.age(current.age)), 12f, muted = true)
        }
        addSpace(18)
        val pack = content ?: return
        val engine = simulationEngine(pack)
        val pending = try { engine.beginYear(current, familyMode) } catch (_: Exception) {
            showText(getString(R.string.error_content), 16f, muted = true); return
        }
        pendingYear = pending
        addSection(getString(R.string.section_event))
        addTitle(pack.text(pending.event.titleKey), 24f)
        card(spatial = true) { showText(pack.text(pending.event.bodyKey), 16f, color(R.color.ananas_ink)) }
        addSpace(6)
        // PDF S1: the authored «سال بعد: …» line belongs on the year screen, before the choice.
        showText(pack.text(pending.event.previewKey), 13f, muted = true)
        addSpace(12)
        addSection(getString(R.string.section_choose))
        if (current.introStage == 3) {
            showText(getString(R.string.first_choice_hint), 13f, muted = true)
            addSpace(8)
        }
        pending.event.choices.forEach { choice ->
            val label = pack.text(choice.labelKey)
            val band = when (choice.consequenceBand) { "low" -> getString(R.string.band_low_accessibility); "high" -> getString(R.string.band_high_accessibility); else -> getString(R.string.band_medium_accessibility) }
            val accessible = getString(R.string.choice_accessibility, label, band)
            page.addView(button(label, primary = false, accessibleLabel = accessible) { selectChoice(choice.key) }, marginParams(bottom = 10, height = 58))
        }
        addSpace(6)
        // The age-up affordance (PDF S1): the year may pass without an authored decision.
        page.addView(
            button(getString(R.string.pass_year_button), primary = false, accessibleLabel = getString(R.string.pass_year_description)) { passYear() },
            marginParams(bottom = 10, height = 52),
        )
        addSpace(18)
        addFooter(getString(R.string.offline_badge))
    }

    private fun renderIntro(current: GameState) {
        addSpace(20)
        val titleId = if (current.introStage == 0) R.string.intro_birth_title else R.string.intro_memory_title
        addEyebrow(getString(R.string.offline_badge))
        addTitle(getString(titleId), 30f)
        addSpace(8)
        when (current.introStage) {
            0 -> {
                val city = cityLabel(current.profile.cityTier)
                val family = familyBandLabel(current.profile.familyBand)
                card(spatial = true) { showText(getString(R.string.intro_birth_body, Fa.digits(current.currentYear.toLong()), city, family), 17f, color(R.color.ananas_ink)) }
                addSpace(20)
                addBody(getString(R.string.intro_birth_button), primary = true) { advanceIntro(1) }
            }
            1 -> {
                card { showText(getString(R.string.intro_memory_body), 17f, color(R.color.ananas_ink)) }
                addSpace(20)
                addBody(getString(R.string.intro_memory_button), primary = true) { advanceIntro(2) }
            }
            else -> {
                card {
                    addSection(getString(R.string.intro_choice_title))
                    showText(getString(R.string.intro_choice_body), 16f, color(R.color.ananas_ink))
                }
                addSpace(14)
                addBody(getString(R.string.intro_play), primary = false) { finishIntroChoice(playedOutside = true) }
                addBody(getString(R.string.intro_read), primary = false) { finishIntroChoice(playedOutside = false) }
            }
        }
        addSpace(20)
        showText(Fa.jDate(current.currentYear, 1, 1, prose = true), 13f, muted = true)
    }

    private fun advanceIntro(nextStage: Int) {
        val current = state ?: return
        val age = if (nextStage == 1) 3 else 5
        val year = current.profile.birthYear + age
        val updated = current.copy(age = age, introStage = nextStage, currentYear = year, world = current.world.copy(year = year, eraId = if (year >= 1404) "e5" else "pre-e5"))
        saveProgress(updated)
    }

    private fun finishIntroChoice(playedOutside: Boolean) {
        val current = state ?: return
        val updatedQualities = current.qualities.toMutableMap()
        if (playedOutside) {
            updatedQualities[Quality.MOOD] = ((updatedQualities[Quality.MOOD] ?: 50) + 5).coerceAtMost(100)
            updatedQualities[Quality.FLAG_PLAYED_OUTSIDE] = 1
        } else {
            updatedQualities[Quality.EDUCATION] = ((updatedQualities[Quality.EDUCATION] ?: 50) + 4).coerceAtMost(100)
            updatedQualities[Quality.FLAG_STUDIED] = 1
        }
        val age = 7
        val year = current.profile.birthYear + age
        val introChoice = if (playedOutside) "played_outside" else "read_book"
        val updated = current.copy(
            age = age, introStage = 3, currentYear = year, qualities = updatedQualities,
            world = current.world.copy(year = year, eraId = if (year >= 1404) "e5" else "pre-e5"),
            choiceLog = current.choiceLog + ChoiceRecord(current.currentYear, "onboarding.age5", introChoice, 1),
        )
        saveProgress(updated)
    }

    private fun saveProgress(updated: GameState) {
        try {
            db.saveProgress(updated)
            state = updated
            resolutionResult = null
            render()
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.error_content), Toast.LENGTH_LONG).show()
        }
    }

    private fun selectChoice(choiceKey: String) {
        val current = state ?: return
        val pending = pendingYear ?: return
        val gameContent = content ?: return
        try {
            val (next, result) = simulationEngine(gameContent).resolveChoice(current, pending, choiceKey)
            commitYearFlow(next, result)
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.error_content), Toast.LENGTH_LONG).show()
            render()
        }
    }

    private fun passYear() {
        val current = state ?: return
        val gameContent = content ?: return
        try {
            // Explicit "age up": the year passes with no authored decision. A "pass" choice
            // record keeps the replay log complete; no cooldown is consumed.
            val (next, result) = simulationEngine(gameContent).passYear(current, familyMode)
            commitYearFlow(next, result)
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.error_content), Toast.LENGTH_LONG).show()
            render()
        }
    }

    private fun simulationEngine(pack: GameContent): SimulationEngine =
        SimulationEngine(pack.events, mapOf("male" to pack.nameTable("male"), "female" to pack.nameTable("female")))

    private fun commitYearFlow(next: GameState, result: YearResult) {
        val finalState = next.copy(introStage = 4)
        db.commitYear(finalState, result)
        state = finalState
        resolutionResult = result
        if (result.died) screen = Screen.EULOGY
        LocalOnlyTelemetry.record("year_advanced", mapOf("age" to result.age, "tick_ms_bucket" to 0))
        if (result.died) LocalOnlyTelemetry.record("life_ended", mapOf("age" to result.age))
        render()
    }

    private fun renderResolution(result: YearResult) {
        val gameContent = content ?: return
        addEyebrow(getString(R.string.section_event))
        val event = gameContent.event(result.eventId)
        addTitle(event?.let { gameContent.text(it.titleKey) } ?: getString(R.string.section_event), 24f)
        card(spatial = true) { showText(gameContent.text(result.bodyKey), 15f, muted = true) }
        if (result.ambient.isNotEmpty() || result.recallKey != null) {
            addSpace(14)
            addSection(getString(R.string.section_ambient))
            result.ambient.forEach { ambient ->
                card { showText(gameContent.text(ambient.bodyKey), 14f, color(R.color.ananas_ink)) }
                addSpace(7)
                ambient.deltas.forEach { delta -> addDelta(delta) }
            }
            result.recallKey?.let { key ->
                val recallText = when (key) {
                    "recall.family.positive" -> getString(R.string.recall_family_positive)
                    "recall.family.negative" -> getString(R.string.recall_family_negative)
                    "recall.spouse.positive" -> getString(R.string.recall_spouse_positive)
                    "recall.spouse.negative" -> getString(R.string.recall_spouse_negative)
                    else -> getString(R.string.recall_family_negative)
                }
                showText(recallText, 13f, muted = true)
                addSpace(7)
            }
        }
        addSpace(18)
        addSection(getString(R.string.section_reason))
        val factors = result.traceFactorKeys.map(gameContent::text).take(3)
        var trace = "چون ${factors.joinToString(" و ")}"
        if (Fa.measure(trace) > 60) trace = "چون ${factors.take(2).joinToString(" و ")}"
        card { showText(trace, 16f, color(R.color.ananas_ink)) }
        if (result.deltas.isNotEmpty()) {
            addSpace(18)
            addSection(getString(R.string.section_changes))
            result.deltas.forEach { delta -> addDelta(delta) }
        }
        addSpace(18)
        addSection(getString(R.string.section_next))
        showText(gameContent.text(result.previewKey), 16f, color(R.color.ananas_ink))
        addSpace(20)
        addBody(getString(R.string.next_year_button), primary = true) {
            resolutionResult = null
            screen = Screen.YEAR
            render()
        }
    }

    private fun addDelta(delta: Delta) {
        // Never leak a raw quality key; never print a doubled sign.
        val label = statLabel(delta.quality) ?: return
        val absAmount = kotlin.math.abs(delta.amount)
        val amount = if (delta.quality == Quality.MONEY || delta.quality == Quality.DEBT ||
            delta.quality == Quality.ASSET_GOLD || delta.quality == Quality.ASSET_PROPERTY
        ) Fa.wa(absAmount.toLong()) else Fa.digits(absAmount.toLong())
        val sign = if (delta.amount > 0) "+" else if (delta.amount < 0) "−" else ""
        card { showText("$label  $sign$amount", 15f, color(R.color.ananas_ink), bold = true, heavy = true) }
        addSpace(7)
    }

    private fun renderProfile() {
        val current = state ?: return
        addTitle(current.profile.name, 26f)
        showText(getString(R.string.profile_subtitle), 14f, muted = true)
        addSpace(16)
        card {
            statRow(getString(R.string.label_age), Fa.age(current.age))
            statRow(getString(R.string.label_status), statusLabel(current))
            statRow(getString(R.string.label_city), cityLabel(current.profile.cityTier))
            statRow(getString(R.string.label_trait), traitLabel(current.profile.startingTrait))
            statRow(getString(R.string.label_family_band), familyBandLabel(current.profile.familyBand))
            if (current.profile.familySurname.isNotBlank()) statRow(getString(R.string.label_lineage), current.profile.familySurname)
            statRow(getString(R.string.stat_money), Fa.money((current.qualities[Quality.MONEY] ?: 0).toLong(), current.currentYear))
            val debt = current.qualities[Quality.DEBT] ?: 0
            if (debt > 0) statRow(getString(R.string.stat_debt), Fa.money(debt.toLong(), current.currentYear))
        }
        addSpace(14)
        listOf(
            Quality.HEALTH to R.string.stat_health, Quality.ENERGY to R.string.stat_energy,
            Quality.MOOD to R.string.stat_mood, Quality.EDUCATION to R.string.stat_education,
            Quality.INTELLIGENCE to R.string.stat_intelligence, Quality.REPUTATION to R.string.stat_reputation,
            Quality.FAMILY_OPINION to R.string.stat_family,
        ).forEach { (key, label) ->
            val value = current.qualities[key] ?: 0
            card {
                val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL }
                row.addView(text(getString(label), 14f, color(R.color.ananas_ink), bold = true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(text(if (value < 0) "−${Fa.digits((-value).toLong())}" else Fa.digits(value.toLong()), 15f, color(R.color.ananas_ink), bold = true))
                target().addView(row)
                addSpace(8)
                val bar = View(this@MainActivity).apply { background = rounded(color(R.color.ananas_soft_green), 6) }
                target().addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(5)))
                addSpace(2)
                val ratio = if (key == Quality.FAMILY_OPINION || key == Quality.REPUTATION) ((value + 100).coerceIn(0, 200) / 2) else value.coerceIn(0, 100)
                showText("${Fa.digits(ratio.toLong())}٪", 11f, muted = true)
            }
            addSpace(8)
        }
        navigationCard(R.string.nav_family, R.string.family_body, Screen.FAMILY)
        navigationCard(R.string.nav_ledger, R.string.ledger_body, Screen.LEDGER)
        navigationCard(R.string.nav_settings, R.string.settings_privacy, Screen.SETTINGS)
        navigationCard(R.string.nav_about, R.string.screen_about_subtitle, Screen.ABOUT)
    }

    private fun renderFamily() {
        val current = state ?: return
        addTitle(getString(R.string.family_title), 26f)
        showText(getString(R.string.family_body), 15f, muted = true)
        addSpace(18)
        card {
            addSection(getString(R.string.family_connection))
            val value = current.qualities[Quality.FAMILY_OPINION] ?: 0
            showText(if (value < 0) "−${Fa.digits((-value).toLong())}" else Fa.digits(value.toLong()), 36f, color(R.color.ananas_ink), bold = true)
            showText(getString(R.string.family_empty), 14f, muted = true)
        }
        addSpace(12)
        current.npcs.sortedBy { it.id }.forEach { npc ->
            card {
                showText(npc.name, 18f, color(R.color.ananas_ink), bold = true)
                addSpace(4)
                showText(if (npc.alive) getString(R.string.npc_alive) else getString(R.string.npc_died), 13f, muted = true)
                addSpace(8)
                val opinion = if (npc.opinion < 0) "−${Fa.digits((-npc.opinion).toLong())}" else Fa.digits(npc.opinion.toLong())
                showText("${getString(R.string.family_connection)}  $opinion", 14f, color(R.color.ananas_ink))
                npc.memories.maxByOrNull { it.year }?.let { memory ->
                    addSpace(8)
                    val line = if (memory.valence > 0) getString(R.string.family_memory_positive, Fa.digits(memory.year.toLong()))
                    else getString(R.string.family_memory_negative, Fa.digits(memory.year.toLong()))
                    showText(line, 13f, muted = true)
                }
            }
            addSpace(10)
        }
        addSpace(18)
        bodyButton(R.string.back_to_year) { goTo(Screen.YEAR) }
    }

    private fun renderLedger() {
        addTitle(getString(R.string.ledger_title), 26f)
        showText(getString(R.string.ledger_body), 15f, muted = true)
        addSpace(18)
        val entries = runCatching { db.loadLedger() }.getOrDefault(emptyList())
        if (entries.isEmpty()) {
            card { showText(getString(R.string.ledger_empty), 16f, muted = true) }
        } else {
            entries.forEach { entry ->
                card {
                    addSection(getString(R.string.ledger_life, Fa.digits(entry.lifeIndex.toLong()), Fa.digits(entry.birthYear.toLong()), entry.deathYear?.let { Fa.digits(it.toLong()) } ?: "—"))
                    showText(traitLabel(runCatching { Trait.valueOf(entry.inheritedTrait) }.getOrDefault(Trait.HARD_WORKING)), 14f, muted = true)
                    val cause = when (entry.cause) { "traffic" -> getString(R.string.death_traffic); "illness" -> getString(R.string.death_illness); "drug" -> getString(R.string.death_drug); "other" -> getString(R.string.death_other); else -> getString(R.string.death_unknown) }
                    showText(cause, 14f, color(R.color.ananas_ink))
                }
                addSpace(10)
            }
        }
        addSpace(10)
        bodyButton(R.string.back_to_year) { goTo(if (state?.profile?.alive == false) Screen.EULOGY else Screen.YEAR) }
    }

    private fun renderSettings() {
        addTitle(getString(R.string.settings_title), 26f)
        showText(getString(R.string.settings_privacy), 15f, muted = true)
        addSpace(16)
        card {
            showText(getString(R.string.family_mode), 17f, color(R.color.ananas_ink), bold = true)
            addSpace(6)
            showText(getString(R.string.family_mode_desc), 13f, muted = true)
            addSpace(12)
            target().addView(button(if (familyMode) getString(R.string.toggle_on) else getString(R.string.toggle_off), primary = familyMode) {
                familyMode = !familyMode
                preferences.edit().putBoolean("family_mode", familyMode).apply()
                render()
            })
        }
        addSpace(12)
        card {
            addSection(getString(R.string.text_size))
            listOf(1.0f to R.string.text_size_standard, 1.15f to R.string.text_size_large, 1.3f to R.string.text_size_largest).forEach { (scale, label) ->
                target().addView(button(getString(label), primary = textScale == scale) {
                    textScale = scale
                    preferences.edit().putFloat("text_scale", scale).apply()
                    render()
                }, marginParams(bottom = 8, height = 50))
            }
        }
        addSpace(14)
        card {
            addSection(getString(R.string.backup_title))
            showText(getString(R.string.backup_description), 14f, muted = true)
            addSpace(12)
            target().addView(button(getString(R.string.backup_export), primary = true) { chooseBackupExport() }, marginParams(bottom = 8, height = 52))
            target().addView(button(getString(R.string.backup_import), primary = false) { chooseBackupImport() }, marginParams(height = 52))
        }
        addSpace(14)
        card { showText(getString(R.string.settings_privacy), 14f, muted = true) }
        addSpace(14)
        page.addView(button(getString(R.string.delete_data), primary = false) { confirmDeleteData() })
    }

    private fun renderAbout() {
        addEyebrow(getString(R.string.offline_badge))
        addTitle(getString(R.string.app_name), 32f)
        showText(getString(R.string.screen_about_subtitle), 16f, muted = true)
        addSpace(16)
        card {
            showText(getString(R.string.about_body), 16f, color(R.color.ananas_ink))
            addSpace(12)
            showText(getString(R.string.rating_label), 15f, color(R.color.ananas_copper), bold = true)
            addSpace(8)
            showText(getString(R.string.about_license), 13f, muted = true)
        }
    }

    private fun renderEulogy() {
        val current = state ?: return
        addEyebrow(getString(R.string.offline_badge))
        addTitle(getString(R.string.eulogy_title), 30f)
        addSpace(8)
        val cause = when (current.profile.deathCause) { "traffic" -> getString(R.string.death_traffic); "illness" -> getString(R.string.death_illness); "drug" -> getString(R.string.death_drug); "other" -> getString(R.string.death_other); else -> getString(R.string.death_unknown) }
        card {
            showText(getString(R.string.eulogy_body, current.profile.name, Fa.ageWords((current.profile.deathYear ?: current.currentYear) - current.profile.birthYear)), 18f, color(R.color.ananas_ink))
            addSpace(12)
            showText(cause, 14f, muted = true)
        }
        addSpace(18)
        bodyButton(R.string.share_eulogy, primary = false) {
            val text = getString(R.string.eulogy_body, current.profile.name, Fa.ageWords((current.profile.deathYear ?: current.currentYear) - current.profile.birthYear)) + "\n" + cause
            val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
            startActivity(Intent.createChooser(intent, getString(R.string.share_eulogy)))
        }
        addSpace(8)
        bodyButton(R.string.nav_ledger, primary = false) { goTo(Screen.LEDGER) }
        addSpace(8)
        bodyButton(R.string.new_life, primary = true) { confirmNewLife() }
    }

    /** The last life is the player's only copy; never silently drop its recovery snapshot. */
    private fun confirmNewLife() {
        val snapshotOk = runCatching { db.snapshotToAutosave() }.getOrDefault(false)
        val hadSave = runCatching { db.hasSave() }.getOrDefault(false)
        if (snapshotOk || !hadSave) {
            startNewLife()
            return
        }
        android.app.AlertDialog.Builder(this)
            .setTitle(R.string.new_life_snapshot_title)
            .setMessage(R.string.new_life_snapshot_body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.new_life_snapshot_confirm) { _, _ -> startNewLife() }
            .show()
    }

    private fun startNewLife() {
        newLife = true
        creationStep = 0
        characterName = ""
        screen = Screen.CREATE
        render()
    }

    private fun navigationCard(titleId: Int, descriptionId: Int, destination: Screen) {
        card {
            showText(getString(titleId), 17f, color(R.color.ananas_ink), bold = true)
            addSpace(5)
            showText(getString(descriptionId), 13f, muted = true)
            addSpace(10)
            target().addView(button(getString(titleId), primary = false, compact = true) { goTo(destination) })
        }
        addSpace(10)
    }

    private fun goTo(destination: Screen) { screen = destination; render() }

    private fun addBody(label: String, primary: Boolean = false, action: () -> Unit) {
        page.addView(button(label, primary = primary, action = action), marginParams(bottom = 10, height = 56))
    }

    private fun bodyButton(labelId: Int, primary: Boolean = true, action: () -> Unit) = addBody(getString(labelId), primary, action)

    private fun optionCard(label: String, description: String, action: () -> Unit) {
        card {
            showText(label, 17f, color(R.color.ananas_ink), bold = true)
            if (description.isNotBlank()) {
                addSpace(5)
                showText(description, 13f, muted = true)
            }
            addSpace(10)
            target().addView(button(label, primary = false, accessibleLabel = label, action = action), marginParams(height = 48))
        }
        addSpace(10)
    }

    private fun card(spatial: Boolean = false, contentBlock: LinearLayout.() -> Unit) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = squircle(color(R.color.ananas_surface), color(R.color.ananas_line))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        if (spatial) {
            val stack = FrameLayout(this).apply {
                clipChildren = false
                clipToPadding = false
                setPadding(0, 0, 0, dp(4))
            }
            val backing = View(this).apply {
                background = squircle(color(R.color.ananas_spatial_back))
                translationY = dp(4).toFloat()
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            stack.addView(backing, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            stack.addView(panel, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            page.addView(stack, marginParams(bottom = 8))
        } else {
            page.addView(panel, marginParams(bottom = 8))
        }
        val previous = activeContainer
        activeContainer = panel
        panel.contentBlock()
        activeContainer = previous
    }

    private fun squircle(fill: Int, stroke: Int? = null): SquircleDrawable =
        SquircleDrawable(fill, stroke, if (stroke == null) 0f else dp(1).toFloat())

    private fun buttonSurface(primary: Boolean): StateListDrawable = StateListDrawable().apply {
        val normal = if (primary) squircle(color(R.color.ananas_ink)) else squircle(color(R.color.ananas_soft_green), color(R.color.ananas_line))
        val pressed = if (primary) squircle(color(R.color.ananas_ink_deep)) else squircle(color(R.color.ananas_spatial_back), color(R.color.ananas_ink))
        addState(intArrayOf(android.R.attr.state_pressed), pressed)
        addState(intArrayOf(), normal)
    }

    private fun target(): LinearLayout = activeContainer ?: page

    private fun showText(value: String, size: Float, textColor: Int? = null, muted: Boolean = false, bold: Boolean = false, heavy: Boolean = false) {
        val view = text(value, size, textColor ?: color(if (muted) R.color.ananas_muted else R.color.ananas_ink), bold, heavy)
        target().addView(view, marginParams())
    }

    private fun addTitle(value: String, size: Float) {
        val view = text(value, size, color(R.color.ananas_ink), bold = true)
        view.setPadding(0, dp(4), 0, dp(8))
        target().addView(view, marginParams(bottom = 4))
    }

    private fun addEyebrow(value: String) {
        val view = text(value, 12f, color(R.color.ananas_copper), bold = true)
        target().addView(view, marginParams(bottom = 10))
    }

    private fun addSection(value: String) {
        val view = text(value, 13f, color(R.color.ananas_muted), bold = true)
        view.setPadding(0, dp(8), 0, dp(8))
        target().addView(view, marginParams(bottom = 2))
    }

    private fun addFooter(value: String) {
        val view = text(value, 11f, color(R.color.ananas_muted)).apply { gravity = Gravity.CENTER_HORIZONTAL }
        target().addView(view, marginParams(top = 8))
    }

    private fun statRow(label: String, value: String) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(text(label, 14f, color(R.color.ananas_muted)), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(text(value, 15f, color(R.color.ananas_ink), bold = true))
        target().addView(row, marginParams(bottom = 12))
    }

    private fun button(label: String, primary: Boolean, compact: Boolean = false, accessibleLabel: String = label, action: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = (if (compact) 13f else 16f) * textScale
            typeface = fontSemiBold
            gravity = Gravity.CENTER
            setTextColor(color(if (primary) R.color.ananas_white else R.color.ananas_ink))
            background = buttonSurface(primary)
            minHeight = dp(if (compact) 42 else 48)
            setPadding(dp(if (compact) 12 else 16), dp(10), dp(if (compact) 12 else 16), dp(10))
            contentDescription = accessibleLabel
            isFocusable = true
            isClickable = true
            setOnClickListener { action() }
        }
    }

    private fun text(value: String, size: Float, textColor: Int, bold: Boolean = false, heavy: Boolean = false): TextView = TextView(this).apply {
        text = value
        textSize = size * textScale
        setTextColor(textColor)
        typeface = if (heavy) fontExtraBold else if (bold) fontSemiBold else fontRegular
        gravity = Gravity.RIGHT
        textDirection = View.TEXT_DIRECTION_RTL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        includeFontPadding = true
        setLineSpacing(dp(2).toFloat(), 1.75f)
        isFocusable = false
    }

    private fun rounded(fill: Int, radiusDp: Int, stroke: Int? = null): GradientDrawable = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun marginParams(bottom: Int = 0, top: Int = 0, height: Int = ViewGroup.LayoutParams.WRAP_CONTENT): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, if (height < 0) height else dp(height)).apply {
            if (bottom > 0 || top > 0) setMargins(0, dp(top), 0, dp(bottom))
        }

    private fun addSpace(height: Int) { target().addView(View(this), LinearLayout.LayoutParams(1, dp(height))) }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
    private fun color(id: Int): Int = getColor(id)

    private fun statusLabel(current: GameState): String = when {
        current.age < 7 -> getString(R.string.status_child)
        (current.qualities[Quality.SERVING] ?: 0) == 1 -> getString(R.string.status_serving)
        (current.qualities[Quality.STUDENT] ?: 0) == 1 -> getString(R.string.status_student)
        (current.qualities[Quality.EMPLOYED] ?: 0) == 1 -> getString(R.string.status_employed)
        else -> getString(R.string.status_open)
    }

    private fun cityLabel(city: CityTier): String = when (city) {
        CityTier.TEHRAN -> getString(R.string.city_tehran)
        CityTier.LARGE_CITY -> getString(R.string.city_large)
        CityTier.SMALL_CITY -> getString(R.string.city_small)
        CityTier.RURAL -> getString(R.string.city_rural)
    }

    private fun familyBandLabel(band: FamilyBand): String = when (band) {
        FamilyBand.LOW -> getString(R.string.band_low)
        FamilyBand.MIDDLE -> getString(R.string.band_middle)
        FamilyBand.HIGH -> getString(R.string.band_high)
    }

    private fun traitLabel(trait: Trait): String = when (trait) {
        Trait.HARD_WORKING -> getString(R.string.trait_hardworking_short)
        Trait.BOLD -> getString(R.string.trait_bold_short)
        Trait.SHY -> getString(R.string.trait_shy_short)
        Trait.CURIOUS -> getString(R.string.trait_curious_short)
        Trait.PATIENT -> getString(R.string.trait_patient_short)
        Trait.LUCKY -> getString(R.string.trait_lucky_short)
    }

    private fun statLabel(key: String): String? = when (key) {
        Quality.HEALTH -> getString(R.string.stat_health)
        Quality.ENERGY -> getString(R.string.stat_energy)
        Quality.MOOD -> getString(R.string.stat_mood)
        Quality.EDUCATION -> getString(R.string.stat_education)
        Quality.INTELLIGENCE -> getString(R.string.stat_intelligence)
        Quality.MONEY -> getString(R.string.stat_money)
        Quality.DEBT -> getString(R.string.stat_debt)
        Quality.REPUTATION -> getString(R.string.stat_reputation)
        Quality.FAMILY_OPINION -> getString(R.string.stat_family)
        Quality.STUDENT -> getString(R.string.stat_student)
        Quality.EMPLOYED -> getString(R.string.stat_employed)
        Quality.SERVING -> getString(R.string.stat_serving)
        Quality.SERVICE_YEARS -> getString(R.string.stat_service_years)
        Quality.ADDICTED -> getString(R.string.stat_addicted)
        Quality.IMPRISONED -> getString(R.string.stat_imprisoned)
        Quality.MARRIED -> getString(R.string.stat_married)
        Quality.PARENT -> getString(R.string.stat_parent)
        Quality.KONKUR_TIER -> getString(R.string.stat_konkur_tier)
        Quality.ASSET_GOLD -> getString(R.string.stat_gold)
        Quality.ASSET_PROPERTY -> getString(R.string.stat_property)
        Quality.FLAG_STUDIED -> getString(R.string.flag_studied_hard)
        Quality.FLAG_PLAYED_OUTSIDE -> getString(R.string.flag_played_outside)
        else -> null
    }

    private fun randomSalt(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val hex = "0123456789abcdef"
        return buildString(bytes.size * 2) {
            bytes.forEach { byte ->
                val value = byte.toInt() and 0xff
                append(hex[value ushr 4]); append(hex[value and 0x0f])
            }
        }
    }

    private companion object {
        const val BACKUP_MIME_TYPE = "application/x-ananas-save"
        const val REQUEST_EXPORT_BACKUP = 4101
        const val REQUEST_IMPORT_BACKUP = 4102
    }
}
