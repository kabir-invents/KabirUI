package com.kabirinvents.kabirlauncher

import androidx.annotation.StringRes

/** Resolve English UI text that is still passed as a String via R.string. */
internal fun uiText(english: String): String {
    val id = englishStringId(english) ?: return english
    return uiString(id).ifBlank { english }
}

internal fun englishStringId(english: String): Int? {
    when (english) {
        "Floating dock" -> return R.string.release65_dock
        "Pinned apps stay visible. The dock outline is off by default; turn it on if you prefer a border." -> return R.string.release65_dock_detail
        "More room on Home" -> return R.string.release65_layout
        "App icons have more space between them. Menus use solid backgrounds." -> return R.string.release65_layout_detail
        "Simpler setup" -> return R.string.release65_intro
        "The introduction walks you through Home, the app drawer, and search one screen at a time." -> return R.string.release65_intro_detail
    }
    englishStringIdPart0(english)?.let { return it }
    englishStringIdPart1(english)?.let { return it }
    englishStringIdPart2(english)?.let { return it }
    englishStringIdPart3(english)?.let { return it }
    englishStringIdPart4(english)?.let { return it }
    englishStringIdPart5(english)?.let { return it }
    englishStringIdPart6(english)?.let { return it }
    englishStringIdPart7(english)?.let { return it }
    englishStringIdPart8(english)?.let { return it }
    englishStringIdPart9(english)?.let { return it }
    englishStringIdPart10(english)?.let { return it }
    englishStringIdPart11(english)?.let { return it }
    englishStringIdPart12(english)?.let { return it }
    englishStringIdPart13(english)?.let { return it }
    englishStringIdPart14(english)?.let { return it }
    englishStringIdPart15(english)?.let { return it }
    englishStringIdPart16(english)?.let { return it }
    englishStringIdPart17(english)?.let { return it }
    englishStringIdPart18(english)?.let { return it }
    englishStringIdPart19(english)?.let { return it }
    englishStringIdPart20(english)?.let { return it }
    englishStringIdPart21(english)?.let { return it }
    englishStringIdPart22(english)?.let { return it }
    return null
}

@StringRes
private fun englishStringIdPart0(english: String): Int? = when (english) {
    " Another saved mode will become active." -> R.string.another_saved_mode_will_become_active
    " Beta" -> R.string.beta
    " else " -> R.string.str_else
    " to " -> R.string.to
    " to folder.children.size)}" -> R.string.to_folder_children_size
    " to power)}" -> R.string.to_power
    " · " -> R.string.str_4
    " ✓" -> R.string.str_3
    "\$BASE_URL/" -> R.string.base_url
    "\$BASE_URL/api/features" -> R.string.base_url_api_features
    "\$KEY_PREFIX\$id" -> R.string.key_prefix_id
    "\$app removed from the drawer" -> R.string.named_app_removed_from_drawer
    "\$app turned off" -> R.string.named_feature_turned_off
    "\$appCount apps added to your home screen" -> R.string.appcount_apps_added_to_your_home_screen
    "\$appCount apps · \$widgetCount widgets · own wallpaper" -> R.string.home_mode_preview_summary
    "\$battery%" -> R.string.battery
    "\$channel release" -> R.string.release_channel_label
    "\$count" -> R.string.count_2
    "\$count / \$max apps" -> R.string.setup_selected_apps_limit
    "\$count / 36 apps (9 per page)" -> R.string.folder_selected_count
    "\$count active notifications" -> R.string.count_active_notifications
    "\$count app widgets selected" -> R.string.setup_app_widgets_selected_count
    "\$count apps" -> R.string.pocket_app_stack_count
    "\$count apps placed" -> R.string.setup_apps_placed_count
    "\$count apps selected. You can edit them on the next screen." -> R.string.setup_selected_apps_summary
    "\$count apps · tap to open in order" -> R.string.pocket_app_stack_detail
    "\$count day streak" -> R.string.pocket_day_streak_singular
    "\$count day to go" -> R.string.pocket_day_to_go_singular
    "\$count day to go · \$date" -> R.string.pocket_countdown_detail_singular
    "\$count days to go" -> R.string.pocket_days_to_go_plural
    "\$count days to go · \$date" -> R.string.pocket_countdown_detail_plural
    "\$count files indexed" -> R.string.files_indexed_count
    "\$count minutes" -> R.string.duration_minutes
    "\$count of 4 widgets selected" -> R.string.setup_widgets_selected_count
    "\$count of 8 saved" -> R.string.saved_profiles_count
    "\$count selected" -> R.string.drawer_selected_count
    "\$count sources" -> R.string.studio_sources_count
    "\$count widgets" -> R.string.app_widget_count
    "\$current of \$total · \$spot" -> R.string.setup_placement_progress
    "\$done of \$total done" -> R.string.pocket_checklist_done_count
    "\$done of \$total today" -> R.string.pocket_daily_done_count
    "\$id.undo" -> R.string.id_undo
    "\$it%" -> R.string.it
    "\$itemKind · \$statusLine" -> R.string.itemkind_statusline
    "\$label battery \$level" -> R.string.battery_trio_description
    "\$label widget preview" -> R.string.widget_preview_accessibility
    "\$label, hold to manage" -> R.string.label_hold_to_manage
    "\$level of 8" -> R.string.battery_style_level_of_eight
    "\$parent\$name/" -> R.string.parent_name
    "\$percent% dim" -> R.string.wallpaper_dim_percent
    "\$rawQuery = \$calculatorResult" -> R.string.rawquery_calculatorresult
    "\$spanW × \$spanH" -> R.string.spanw_spanh
    "\$streak day checked in" -> R.string.pocket_checkin_streak_singular
    "\$streak day in a row" -> R.string.pocket_streak_days_singular
    "\$streak days checked in" -> R.string.pocket_checkin_streak_plural
    "\$streak days in a row" -> R.string.pocket_streak_days_plural
    "\$value%" -> R.string.value
    "%\$query%" -> R.string.query_2
    "%02d:%02d" -> R.string.n_02d_02d
    "%1\$d of 14 selected" -> R.string.mode_selected_count
    "%1\$s · score customized with the slider" -> R.string.tier_customized_hint
    "&c=apps" -> R.string.c_apps
    ")?.optDouble(" -> R.string.optdouble
    ")}&count=5&language=en&format=json" -> R.string.count_5_language_en_format_json
    "+-*/%.() \\t" -> R.string.t_2
    ", 1.0) ?: json.optDouble(" -> R.string.n_1_0_json_optdouble
    ", true)) " -> R.string.str_true
    ",Date())}" -> R.string.date
    ",Date(e.target))}" -> R.string.date_e_target
    ",Date(now))}" -> R.string.date_now
    ",Locale.getDefault()).format(now)}" -> R.string.locale_getdefault_format_now
    "-beta" -> R.string.beta_2
    "/headlines/section/topic/BUSINESS" -> R.string.headlines_section_topic_business
    "/headlines/section/topic/ENTERTAINMENT" -> R.string.headlines_section_topic_entertainment
    "/headlines/section/topic/SCIENCE" -> R.string.headlines_section_topic_science
    "/headlines/section/topic/TECHNOLOGY" -> R.string.headlines_section_topic_technology
    "/headlines/section/topic/WORLD" -> R.string.headlines_section_topic_world
    "1 carton" -> R.string.n_1_carton
    "1 loaf" -> R.string.n_1_loaf
    "1 of 2 done today" -> R.string.n_1_of_2_done_today
    "10 presets" -> R.string.n_10_presets
    "1080p" -> R.string.n_1080p
    "2 × 2" -> R.string.n_2_2
    "23°  Clear" -> R.string.n_23_clear
    "23Â°  Clear" -> R.string.n_23_clear
    "24-hour time" -> R.string.n_24_hour_time
    "4 pieces" -> R.string.n_4_pieces
    "4 × 1" -> R.string.n_4_1
    "4 × 2" -> R.string.n_4_2
    "720p" -> R.string.n_720p
    "72°, Clear" -> R.string.n_72_clear
    "72Â°, Clear" -> R.string.n_72_clear
    ":\$seconds" -> R.string.seconds
    ":mm:ss" -> R.string.mm_ss
    "; DrawerSortMode.MOST_USED -> " -> R.string.drawersortmode_most_used
    "; DrawerSortMode.NEWEST -> " -> R.string.drawersortmode_newest
    ";else->" -> R.string.else_2
    "@kabir_invents" -> R.string.kabir_invents
    "A calm pace with restrained movement." -> R.string.a_calm_pace_with_restrained_movement
    else -> null
}

@StringRes
private fun englishStringIdPart1(english: String): Int? = when (english) {
    "A clear view of the devices you carry." -> R.string.a_clear_view_of_the_devices_you_carry
    "A familiar 4 × 6 home with wallpaper-matched color." -> R.string.a_familiar_4_6_home_with_wallpaper_matched_color
    "A familiar look everywhere" -> R.string.a_familiar_look_everywhere
    "A glassy ring for your phone, watch, and earbuds" -> R.string.a_glassy_ring_for_your_phone_watch_and_earbuds
    "A home screen shaped around your apps" -> R.string.welcome_copy
    "A left-of-home Google News feed with topic chips. Tap any story to open it in your browser." -> R.string.a_left_of_home_google_news_feed_with_topic_chips_6d76af9e
    "A list for your next shop" -> R.string.a_list_for_your_next_shop
    "A little fresh air" -> R.string.a_little_fresh_air
    "A little space for focused work." -> R.string.a_little_space_for_focused_work
    "A measured, familiar launcher feel." -> R.string.a_measured_familiar_launcher_feel
    "A new look for KabirUI" -> R.string.a_new_look_for_kabirui
    "A quieter home screen" -> R.string.a_quieter_home_screen
    "A quieter way to catch up on the day" -> R.string.a_quieter_way_to_catch_up_on_the_day
    "A short list for today" -> R.string.a_short_list_for_today
    "A small thought, kept close." -> R.string.a_small_thought_kept_close
    "A soft-square silhouette with rounded corners." -> R.string.a_soft_square_silhouette_with_rounded_corners
    "A steady pace with comfortable movement." -> R.string.a_steady_pace_with_comfortable_movement
    "A still home screen and instant app drawer." -> R.string.a_still_home_screen_and_instant_app_drawer
    "A streak grows when you check in on consecutive days." -> R.string.a_streak_grows_when_you_check_in_on_consecutive_days
    "A thought to keep" -> R.string.a_thought_to_keep
    "A tighter list for quickly scanning long libraries." -> R.string.a_tighter_list_for_quickly_scanning_long_libraries
    "A timer for the task at hand" -> R.string.a_timer_for_the_task_at_hand
    "A timer you can start from home" -> R.string.a_timer_you_can_start_from_home
    "A to Z after essentials" -> R.string.a_to_z_after_essentials
    "AP" -> R.string.ap
    "APP LIBRARY STYLES" -> R.string.app_library_styles
    "Aa" -> R.string.aa
    "About & support" -> R.string.settings_about
    "About phone" -> R.string.about_phone
    "Accent" -> R.string.accent
    "Accent Rule" -> R.string.accent_rule
    "Accent color" -> R.string.accent_color
    "Access approved" -> R.string.notification_access_approved
    "Accessibility" -> R.string.settings_accessibility
    "Accessibility styles" -> R.string.accessibility_styles
    "Accounts" -> R.string.accounts
    "Actions for \$appLabel" -> R.string.actions_for_applabel
    "Active" -> R.string.active
    "Active now" -> R.string.active_now
    "Adaptive Home" -> R.string.settings_adaptive_home
    "Adaptive Home example preview. Sample suggestions, no usage history is read." -> R.string.adaptive_home_example_preview_sample_suggestions_no_usage_hi
    "Adaptive Home learning cleared." -> R.string.adaptive_home_learning_cleared
    "Add" -> R.string.add
    "Add \$title widget" -> R.string.add_title_widget
    "Add a date" -> R.string.add_a_date
    "Add a feature or tool to see it here." -> R.string.add_a_feature_or_tool_to_see_it_here
    "Add a few small priorities for today." -> R.string.add_a_few_small_priorities_for_today
    "Add a habit" -> R.string.add_a_habit
    "Add a habit and check it off when you complete it." -> R.string.add_a_habit_and_check_it_off_when_you_complete_it
    "Add a matching countdown widget to home" -> R.string.add_a_matching_countdown_widget_to_home
    "Add a name first." -> R.string.add_a_name_first
    "Add a priority" -> R.string.add_a_priority
    "Add a second home screen to use schedules" -> R.string.mode_schedule_needs_two
    "Add a widget to your home screen." -> R.string.add_a_widget_to_your_home_screen
    "Add an item" -> R.string.add_an_item
    "Add apps" -> R.string.add_apps
    "Add apps and widgets here." -> R.string.add_apps_and_widgets_here
    "Add date" -> R.string.add_date
    "Add folder" -> R.string.add_folder
    "Add groceries or errands with optional quantities, check them off as you go, and keep the list stored on this device." -> R.string.add_groceries_or_errands_with_optional_quantitie_5b6b9882
    "Add items and optional quantities" -> R.string.add_items_and_optional_quantities
    "Add schedule" -> R.string.add_schedule
    "Add some text first." -> R.string.add_some_text_first
    "Add to dock" -> R.string.add_to_dock
    "Add to home" -> R.string.add_to_home
    "Add tool" -> R.string.add_tool
    "Add what you need and check it off in the shop." -> R.string.add_what_you_need_and_check_it_off_in_the_shop
    "Add widgets from your installed apps, or skip." -> R.string.add_widgets_from_your_installed_apps_or_skip
    "Added to home page \$page" -> R.string.added_to_home_page
    "Adjust crop, brightness, and color." -> R.string.adjust_crop_brightness_and_color
    "Adjust how much motion and blur you see." -> R.string.effects_description
    "Adjust individual settings" -> R.string.adjust_individual_settings
    "Adjust motion and blur" -> R.string.settings_performance_sub
    "Adjust readability and touch controls." -> R.string.adjust_readability_and_touch_controls
    "Adjust shapes, sizes, labels, packs, and badges, then save different icon looks as profiles." -> R.string.adjust_shapes_sizes_labels_packs_and_badges_then_b79efcad
    "Adjust text size, contrast, and touch targets. Save and export comfortable profiles for different needs." -> R.string.adjust_text_size_contrast_and_touch_targets_save_7a1c2c28
    "Adjust the performance score beside a phone preview. One slider controls motion, glass, and blur, and your choice is saved." -> R.string.changelog_phone_performance_detail
    "Adjust this motion style" -> R.string.adjust_this_motion_style
    "Adjusts background tint and transparency." -> R.string.adjusts_background_tint_and_transparency
    "After app results" -> R.string.after_app_results
    "Agenda Tile" -> R.string.agenda_tile
    "Agree and continue" -> R.string.agree_and_continue
    "Agree to the \$title" -> R.string.agree_to_the_title
    "Album art" -> R.string.album_art
    "Alignment" -> R.string.alignment
    "All" -> R.string.all
    "All \$count" -> R.string.setup_all_count
    "All Apps" -> R.string.all_apps_2
    "All apps" -> R.string.all_apps
    "All done for now" -> R.string.all_done_for_now
    "All set" -> R.string.all_set
    "Allow KabirUI to search your contacts" -> R.string.allow_kabirui_to_search_your_contacts
    "Allow access to find contacts by name" -> R.string.contact_access_action
    "Allow contact search" -> R.string.allow_contact_search
    "Allow notification access so the widget can show what's playing and control playback." -> R.string.allow_notification_access_so_the_widget_can_show_whats_playi
    "Allow notification access to see and control your music. You can still add the widget now." -> R.string.allow_notification_access_to_see_and_control_your_music_you
    "Alphabetical app index" -> R.string.alphabetical_app_index
    "Amber" -> R.string.amber
    "Analog" -> R.string.analog
    "Analog Dial" -> R.string.analog_dial
    else -> null
}

@StringRes
private fun englishStringIdPart2(english: String): Int? = when (english) {
    "Android animations are off, so KabirUI keeps motion disabled." -> R.string.android_animations_are_off_so_kabirui_keeps_moti_af168fd8
    "Android could not open the Home app chooser. Open your phone's Default apps settings and choose KabirUI." -> R.string.android_could_not_open_the_home_app_chooser_open_6726e64d
    "Android guides" -> R.string.android_guides
    "Android widgets, Usage Access, and hidden app lock aren't included in backups and need to be set up again after restoring." -> R.string.android_widgets_usage_access_and_hidden_app_lock_arent_inclu
    "Animations" -> R.string.animations
    "App" -> R.string.app
    "App Stacks" -> R.string.app_stacks
    "App categories" -> R.string.app_categories
    "App details" -> R.string.app_details
    "App drawer" -> R.string.settings_app_drawer
    "App drawer actions" -> R.string.app_drawer_actions
    "App drawer and widget picker" -> R.string.app_drawer_and_widget_picker
    "App drawer preview with installed apps and search" -> R.string.intro_drawer_preview_cd
    "App drawer preview. The selected preset controls the drawer movement and transition speed." -> R.string.app_drawer_preview_the_selected_preset_controls_the_drawer_m
    "App drawer settings" -> R.string.app_drawer_settings
    "App drawer styles" -> R.string.app_drawer_styles
    "App first" -> R.string.app_first
    "App first · local" -> R.string.app_first_local
    "App groups" -> R.string.app_groups
    "App labels" -> R.string.app_labels
    "App labels and widgets use this font." -> R.string.app_labels_and_widgets_use_this_font
    "App names and icons" -> R.string.app_names_and_icons
    "App options" -> R.string.app_options
    "App options for \$label" -> R.string.app_options_for_label
    "App shortcuts" -> R.string.app_shortcuts
    "App suggestions" -> R.string.app_suggestions
    "App widget" -> R.string.app_widget
    "App widget options" -> R.string.app_widget_options
    "App widgets" -> R.string.app_widgets
    "Apples" -> R.string.apples
    "Applies to KabirUI screens, built-in widgets, and app labels." -> R.string.applies_to_kabirui_screens_built_in_widgets_and_app_labels
    "Apply" -> R.string.apply
    "Apply one font across KabirUI screens, built-in widgets, and app labels." -> R.string.apply_one_font_across_kabirui_screens_built_in_w_c4c2d5b8
    "Apply to \$mode" -> R.string.wallpaper_apply_to_mode
    "Applying setup…" -> R.string.applying_setup
    "Applying…" -> R.string.applying
    "Apps" -> R.string.apps
    "Apps & search" -> R.string.settings_section_apps_search
    "Apps couldnât load" -> R.string.apps_couldn_t_load
    "Apps couldn’t load" -> R.string.apps_couldn_t_load
    "Apps in this category will return to their default categories." -> R.string.apps_in_this_category_will_return_to_their_default_categorie
    "Apps moved to \$name." -> R.string.drawer_apps_moved_to_category
    "Apps returned to their automatic categories." -> R.string.apps_returned_to_their_automatic_categories
    "Apps to show" -> R.string.apps_to_show
    "Apps you open every day. Now uses these while it learns your routine." -> R.string.apps_you_open_every_day_now_uses_these_while_it_learns_your
    "Apps you open will show up here." -> R.string.apps_you_open_will_show_up_here
    "Apps, contacts, settings, files, web, and Play Store." -> R.string.apps_contacts_settings_files_web_and_play_store
    "Apps: \$count" -> R.string.folder_app_count
    "Arc Ladder" -> R.string.arc_ladder
    "Arc Segments" -> R.string.arc_segments
    "Arrange apps" -> R.string.arrange_apps
    "Arrange this home" -> R.string.arrange_this_home
    "Artwork and controls for your active player" -> R.string.artwork_and_controls_for_your_active_player
    "Asia/Singapore" -> R.string.asia_singapore
    "Aura Arc" -> R.string.aura_arc
    "Auto (Digital Wellbeing)" -> R.string.auto_pick_digital_wellbeing
    "Auto-arrange apps" -> R.string.auto_arrange_apps
    "Auto-pick" -> R.string.auto_pick_apps
    "Auto-pick recent apps, or choose them yourself." -> R.string.auto_pick_recent_or_choose
    "Auto-pick using recent activity, or choose apps yourself." -> R.string.auto_pick_recent_activity_or_choose
    "Auto-picks apps based on your recent activity. You can edit the list next." -> R.string.auto_pick_recent_activity
    "Automatic category" -> R.string.automatic_category
    "Automatically switch modes at set times during the week." -> R.string.automatically_switch_modes_at_set_times_during_the_week
    "AâZ" -> R.string.a_z
    "A–Z" -> R.string.a_z
    "BATTERY COLLECTION" -> R.string.battery_collection
    "Back" -> R.string.back
    "Back to recommendation" -> R.string.tier_back_to_recommendation
    "Background" -> R.string.background
    "Background opacity" -> R.string.background_opacity
    "Background opacity · \$percent%" -> R.string.pocket_background_opacity_percent
    "Background tint" -> R.string.background_tint
    "Backup & transfer" -> R.string.settings_backup
    "Backup created and ready to transfer." -> R.string.backup_created_and_ready_to_transfer
    "Backup restored. Your home modes and settings are ready." -> R.string.backup_restored_your_home_modes_and_settings_are_ready
    "Badge size" -> R.string.badge_size
    "Balanced" -> R.string.balanced
    "Balanced  ·  4 × 6" -> R.string.balanced_4_6
    "Balanced icons with apps sorted A to Z." -> R.string.balanced_icons_with_apps_sorted_a_to_z
    "Bars" -> R.string.bars
    "Battery" -> R.string.battery_2
    "Battery \$battery percent" -> R.string.battery_battery_percent
    "Battery \$battery%" -> R.string.battery_battery
    "Battery Capsule" -> R.string.battery_capsule
    "Battery Saver is off." -> R.string.tier_battery_saver_off
    "Battery Saver is on. Android may limit background animations." -> R.string.tier_battery_saver_on
    "Battery level and charging status" -> R.string.battery_level_and_charging_status
    "Battery level unavailable" -> R.string.battery_level_unavailable
    "Battery status" -> R.string.battery_status
    "Battery style" -> R.string.battery_style
    "Battery widget" -> R.string.battery_widget
    "Battery: \$name" -> R.string.setup_battery_style_name
    "Beacon" -> R.string.beacon
    "Before other results" -> R.string.before_other_results
    "Before you continue" -> R.string.before_you_continue
    "Birthday" -> R.string.birthday
    "Black contour curves" -> R.string.black_contour_curves
    "Blue" -> R.string.blue
    "Blueprint" -> R.string.blueprint
    "Bluetooth" -> R.string.bluetooth
    else -> null
}

@StringRes
private fun englishStringIdPart3(english: String): Int? = when (english) {
    "Blurred background." -> R.string.blurred_background_description
    "Bold" -> R.string.bold
    "Bold labels" -> R.string.bold_labels
    "Bright" -> R.string.bright
    "Browse and download KabirUI wallpaper packs" -> R.string.settings_wallpaper_market_sub
    "Browse apps and widgets in more compact layouts. Hold an app or widget to see its actions." -> R.string.browse_apps_and_widgets_in_more_compact_layouts_a3587fec
    "Browse the wallpaper collection, preview a look, save favorites, and apply a wallpaper to your home screen." -> R.string.browse_the_wallpaper_collection_preview_a_look_s_4a894489
    "Browse wallpapers or pick a photo" -> R.string.browse_wallpapers_or_pick_a_photo
    "Browser" -> R.string.browser_2
    "Build a drawer style from grid, list, density, and sorting presets. Save libraries and transfer your styles." -> R.string.build_a_drawer_style_from_grid_list_density_and_3017364d
    "Build app-library layouts from grid, list, density, and sorting styles. Save and transfer setups." -> R.string.build_app_library_layouts_from_grid_list_density_95ad1b74
    "Build routines that switch between your saved home setups on a schedule, when you open selected apps, connect headphones, join Wi-Fi, unlock your phone, turn off the screen, or when battery and power conditions change." -> R.string.build_routines_that_switch_between_your_saved_ho_834072cd
    "Built into KabirUI. You can customize or hide this shortcut here, or manage it in KabirUI Market." -> R.string.built_into_kabirui_you_can_customize_or_hide_this_shortcut_h
    "Built into Settings" -> R.string.built_into_settings
    "Built into Settings under Look. Open it to apply presets or save profiles on this phone." -> R.string.built_into_settings_under_look_open_it_to_apply_b01c4635
    "Built-in" -> R.string.built_in
    "Built-in categories cannot be deleted." -> R.string.built_in_categories_cannot_be_deleted
    "Built-in category names cannot be changed." -> R.string.built_in_category_names_cannot_be_changed
    "Built-in widgets" -> R.string.built_in_widgets
    "Business" -> R.string.news_topic_business
    "Cached" -> R.string.cached
    "Calendar Split" -> R.string.calendar_split
    "Call this number" -> R.string.call_this_number
    "Camera" -> R.string.camera
    "Cancel" -> R.string.cancel
    "Capture notes, pin important items, and search your local notes. Add a quick note widget from the launcher’s widget picker." -> R.string.capture_notes_pin_important_items_and_search_you_a6c22ee8
    "Card spacing shows movement · the lower bar shows speed" -> R.string.card_spacing_shows_movement_the_lower_bar_shows_speed
    "Card spacing shows movement Â· the lower bar shows speed" -> R.string.card_spacing_shows_movement_the_lower_bar_shows_speed
    "Cards and menus move with a traditional pace." -> R.string.cards_and_menus_move_with_a_traditional_pace
    "Categories" -> R.string.categories
    "Category name" -> R.string.category_name
    "Category names can be up to \$MAX_CATEGORY_NAME_LENGTH characters." -> R.string.category_names_can_be_up_to_max_category_name_le_7b09b69c
    "Cell Stack" -> R.string.cell_stack
    "Celsius (°C)" -> R.string.celsius_c
    "Celsius (Â°C)" -> R.string.celsius_c
    "Center" -> R.string.center
    "Change icon or name" -> R.string.change_icon_or_name
    "Change photo" -> R.string.change_photo
    "Change wallpaper" -> R.string.change_wallpaper
    "Changes apply to this widget only." -> R.string.changes_apply_to_this_widget_only
    "Changes in this update." -> R.string.changes_in_this_update
    "Changes with battery level and charging." -> R.string.changes_with_battery_level_and_charging
    "Changing duration resets the timer." -> R.string.changing_duration_resets_the_timer
    "Charge Beads" -> R.string.charge_beads
    "Charge Ladder" -> R.string.charge_ladder
    "Charging" -> R.string.charging
    "Check each one off once a day" -> R.string.check_each_one_off_once_a_day
    "Check off items from your home screen" -> R.string.check_off_items_from_your_home_screen
    "Check off priorities as you go" -> R.string.check_off_priorities_as_you_go
    "Check the time, weather, and battery right on your home screen." -> R.string.check_the_time_weather_and_battery_right_on_your_home_screen
    "Check things off as you shop" -> R.string.check_things_off_as_you_shop
    "Check your connection and try again." -> R.string.check_your_connection_and_try_again
    "Check your setup before finishing." -> R.string.check_your_setup_before_finishing
    "Chill" -> R.string.chill
    "Choose a city" -> R.string.choose_a_city
    "Choose a city in widget settings" -> R.string.choose_a_city_in_widget_settings
    "Choose a clear or frosted background when search is open. You can change this anytime in Settings." -> R.string.choose_a_clear_or_frosted_background_when_search_is_open_you
    "Choose a drawer layout or adjust individual options." -> R.string.choose_a_drawer_layout_or_adjust_individual_options
    "Choose a few habits to keep" -> R.string.choose_a_few_habits_to_keep
    "Choose a few things for today." -> R.string.choose_a_few_things_for_today
    "Choose a folder to search" -> R.string.choose_a_folder_to_search
    "Choose a future time." -> R.string.choose_a_future_time
    "Choose a home layout, tune the details, and save, copy, export, or import named styles." -> R.string.choose_a_home_layout_tune_the_details_and_save_c_8a25433c
    "Choose a launcher-wide motion preset, compare its speed and feel, and preview it before you settle on a style." -> R.string.choose_a_launcher_wide_motion_preset_compare_its_8c471227
    "Choose a layout" -> R.string.choose_a_layout
    "Choose a layout, then adjust grid and colors." -> R.string.choose_a_layout_then_adjust_grid_and_colors
    "Choose a level" -> R.string.tier_choose_experience
    "Choose a photo to preview" -> R.string.choose_a_photo_to_preview
    "Choose a player and display options." -> R.string.choose_a_player_and_display_options
    "Choose a search style and the results to include." -> R.string.choose_a_search_style_and_the_results_to_include
    "Choose a session length" -> R.string.choose_a_session_length
    "Choose a star rating to continue." -> R.string.feedback_empty_rating_error
    "Choose a style" -> R.string.choose_a_style
    "Choose a style and accent color." -> R.string.choose_a_style_and_accent_color
    "Choose a style and customize details." -> R.string.choose_a_style_and_customize_details
    "Choose a style for your home screen, icons, or drawer" -> R.string.settings_saved_looks_sub
    "Choose actions for taps and swipes." -> R.string.choose_actions_for_taps_and_swipes
    "Choose an app to continue." -> R.string.choose_an_app_to_continue
    "Choose an available category." -> R.string.choose_an_available_category
    "Choose an icon style, then adjust the details." -> R.string.choose_an_icon_style_then_adjust_the_details
    "Choose apps" -> R.string.choose_apps
    "Choose apps and arrange your home screen" -> R.string.choose_apps_and_arrange_your_home_screen
    "Choose apps for this home" -> R.string.choose_apps_for_home
    "Choose apps you open every day so Now is useful from the start." -> R.string.choose_apps_you_open_every_day_so_now_is_useful_from_the_sta
    "Choose at least one app." -> R.string.choose_at_least_one_app
    "Choose backup" -> R.string.choose_backup
    "Choose custom icon" -> R.string.choose_custom_icon
    "Choose date and time" -> R.string.choose_date_and_time
    "Choose density and sort order" -> R.string.choose_density_and_sort_order
    "Choose double-tap and swipe actions, save gesture profiles, and transfer your favorite routines." -> R.string.choose_double_tap_and_swipe_actions_save_gesture_78fdb0ea
    "Choose from ten motion presets" -> R.string.choose_from_ten_motion_presets
    "Choose grid or free placement" -> R.string.choose_grid_or_free_placement
    "Choose habits, check each one off for today, and see the current consecutive-day streak stored on this device." -> R.string.choose_habits_check_each_one_off_for_today_and_s_c1f67ed2
    "Choose how KabirUI moves" -> R.string.choose_how_kabirui_moves
    "Choose how pages and controls move." -> R.string.choose_how_pages_and_controls_move
    "Choose how the background looks when search is open." -> R.string.choose_how_the_background_looks_when_search_is_open
    "Choose labels and notification badges" -> R.string.choose_labels_and_notification_badges
    "Choose mode" -> R.string.choose_mode
    "Choose myself" -> R.string.choose_myself
    "Choose or edit your wallpaper." -> R.string.choose_or_edit_your_wallpaper
    else -> null
}

@StringRes
private fun englishStringIdPart4(english: String): Int? = when (english) {
    "Choose photo" -> R.string.choose_photo
    "Choose text scale and spacing" -> R.string.choose_text_scale_and_spacing
    "Choose the language for KabirUI. You can change this anytime in Settings." -> R.string.language_page_copy
    "Choose the sources Search can use" -> R.string.choose_the_sources_search_can_use
    "Choose topics" -> R.string.news_for_you_topics
    "Choose up to 14 apps." -> R.string.choose_mode_apps_limit
    "Choose up to 14 apps. You can change this anytime." -> R.string.choose_up_to_14_apps_you_can_change_this_anytime
    "Choose what Quick Search finds" -> R.string.choose_what_quick_search_finds
    "Choose what shows up in search" -> R.string.choose_what_shows_up_in_search
    "Choose when a home screen turns on." -> R.string.automatically_switch_modes_at_set_times_during_the_week
    "Choose your feel" -> R.string.choose_your_feel
    "Circle" -> R.string.circle
    "Circuit Ring" -> R.string.circuit_ring
    "Citrus" -> R.string.citrus
    "City and temperature unit." -> R.string.city_and_temperature_unit
    "City search failed. Check your connection and try again." -> R.string.city_search_failed_check_your_connection_and_try_again
    "Classic" -> R.string.classic
    "Clean Light" -> R.string.clean_light
    "Clear" -> R.string.clear
    "Clear Adaptive Home learning" -> R.string.clear_adaptive_home_learning
    "Clear app search" -> R.string.clear_app_search
    "Clear city search" -> R.string.clear_city_search
    "Clear face" -> R.string.clear_face
    "Clear folder search" -> R.string.clear_folder_search
    "Clear learned history and Now-open counts. Daily picks stay." -> R.string.clear_learned_history_and_now_open_counts_daily_picks_stay
    "Clear search" -> R.string.clear_search
    "Clear settings search" -> R.string.settings_clear_search_cd
    "Clear sky" -> R.string.clear_sky
    "Clear transitions with a fuller motion range." -> R.string.clear_transitions_with_a_fuller_motion_range
    "Clock" -> R.string.clock_2
    "Clock & weather" -> R.string.settings_clock_weather
    "Clock and weather" -> R.string.clock_and_weather
    "Clock details" -> R.string.clock_details
    "Clock layout" -> R.string.clock_layout
    "Clock settings" -> R.string.clock_settings
    "Clock style" -> R.string.clock_style
    "Clock typeface" -> R.string.clock_typeface
    "Clock widget" -> R.string.clock_widget
    "Clock: \$name" -> R.string.setup_clock_style_name
    "Close" -> R.string.close
    "Close app drawer" -> R.string.close_app_drawer
    "Close search" -> R.string.close_search
    "Clouds: \$percent%" -> R.string.weather_cloud_cover
    "Cloudy" -> R.string.cloudy
    "Cobalt" -> R.string.cobalt
    "Collect useful websites, maps, and deep links with labels so you can open them again quickly." -> R.string.collect_useful_websites_maps_and_deep_links_with_4704e96b
    "Color" -> R.string.color_2
    "Color tone" -> R.string.color_tone
    "Column Cell" -> R.string.column_cell
    "Columns" -> R.string.columns
    "Columns, rows, accent, lock, free placement" -> R.string.settings_preset_home_sub
    "Comet Arc" -> R.string.comet_arc
    "Comfortable" -> R.string.comfortable
    "Comfortable grid" -> R.string.comfortable_grid
    "Comfortable · 100%" -> R.string.comfortable_100
    "Comment (optional)" -> R.string.feedback_comment_label
    "Compact" -> R.string.compact
    "Compact list" -> R.string.compact_list
    "Completed sessions will show up here." -> R.string.completed_sessions_will_show_up_here
    "Completed widget sessions will appear here." -> R.string.completed_widget_sessions_will_appear_here
    "Conditions and forecast for your chosen city" -> R.string.conditions_and_forecast_for_your_chosen_city
    "Configure widget" -> R.string.configure_widget
    "Confirm it’s you to view apps hidden in KabirUI." -> R.string.confirm_it_s_you_to_view_apps_hidden_in_kabirui
    "Connect your music" -> R.string.connect_your_music
    "Connected batteries" -> R.string.connected_batteries
    "Contacts" -> R.string.contacts
    "Continue" -> R.string.s_continue
    "Continue with %1\$s" -> R.string.tier_continue_with
    "Continuous" -> R.string.continuous
    "Continuous (default)" -> R.string.continuous_default
    "Contour" -> R.string.contour
    "Contour Line" -> R.string.contour_line
    "Cool" -> R.string.cool
    "Copied." -> R.string.copied
    "Copy" -> R.string.copy
    "Copy a note or add the quick note widget" -> R.string.copy_a_note_or_add_the_quick_note_widget
    "Copy a snippet with one tap" -> R.string.copy_a_snippet_with_one_tap
    "Copy saved" -> R.string.copy_saved
    "Copy saved style" -> R.string.copy_saved_style
    "Copy stays editable on this phone. The original style is kept." -> R.string.copy_stays_editable_on_this_phone_the_original_s_45a26f9c
    "Copy your setup to a file, or restore one" -> R.string.settings_backup_sub
    "Coral" -> R.string.coral
    "Core Glow" -> R.string.core_glow
    "Corner" -> R.string.corner
    "Could not apply your wallpaper. Your choices are saved; try again or choose another wallpaper." -> R.string.setup_wallpaper_apply_error
    "Could not export this style pack." -> R.string.could_not_export_this_style_pack
    "Could not import selected photo (\$sourceInfo)" -> R.string.could_not_import_selected_photo_sourceinfo
    "Could not import this style pack." -> R.string.could_not_import_this_style_pack
    "Could not load icon packs. Try again later." -> R.string.icon_packs_load_failed
    "Could not save this style." -> R.string.could_not_save_this_style
    "Could not send this. Check your connection and try again." -> R.string.feedback_network_error
    "Could not update %1\$s. Try again." -> R.string.settings_feature_change_error
    "Could not update KabirUI item \$id" -> R.string.could_not_update_kabirui_item_id
    "Couldn't load widgets." -> R.string.couldnt_load_widgets
    "Couldn't load widgets. You can add them later from the home screen." -> R.string.couldnt_load_widgets_you_can_add_them_later_from_the_home_sc
    "Couldn't read a folder. Remove and add it again." -> R.string.couldnt_read_a_folder_remove_and_add_it_again
    "Couldnât find space for that widget. Try a smaller size." -> R.string.couldn_t_find_space_for_that_widget_try_a_smaller_size
    "Couldnât keep access to that image. Try choosing it again." -> R.string.couldn_t_keep_access_to_that_image_try_choosing_it_again
    "Couldnât open that link." -> R.string.couldn_t_open_that_link
    "Couldnât open the widget settings." -> R.string.couldn_t_open_the_widget_settings
    else -> null
}

@StringRes
private fun englishStringIdPart5(english: String): Int? = when (english) {
    "Couldnât open your photos. Try again." -> R.string.couldn_t_open_your_photos_try_again
    "Couldnât save access to that folder. Try again." -> R.string.couldn_t_save_access_to_that_folder_try_again
    "Couldnât save the wallpaper. Try again." -> R.string.couldn_t_save_the_wallpaper_try_again
    "Couldnât update this item. Try again." -> R.string.couldn_t_update_this_item_try_again
    "Couldn’t auto-pick apps. Choose them yourself." -> R.string.auto_pick_apps_failed
    "Couldn’t delete that category." -> R.string.couldn_t_delete_that_category
    "Couldn’t find space for that widget. Try a smaller size." -> R.string.couldn_t_find_space_for_that_widget_try_a_smaller_size
    "Couldn’t keep access to that image. Try choosing it again." -> R.string.couldn_t_keep_access_to_that_image_try_choosing_it_again
    "Couldn’t load wallpapers. Check your connection and retry." -> R.string.couldn_t_load_wallpapers_check_your_connection_and_retry
    "Couldn’t open that link." -> R.string.couldn_t_open_that_link
    "Couldn’t open the widget settings." -> R.string.couldn_t_open_the_widget_settings
    "Couldn’t open your photos. Try again." -> R.string.couldn_t_open_your_photos_try_again
    "Couldn’t prepare this wallpaper. Try adjusting the photo and applying again." -> R.string.wallpaper_prepare_error
    "Couldn’t save access to that folder. Try again." -> R.string.couldn_t_save_access_to_that_folder_try_again
    "Couldn’t save that category." -> R.string.couldn_t_save_that_category
    "Couldn’t save the wallpaper. Try again." -> R.string.couldn_t_save_the_wallpaper_try_again
    "Couldn’t update \$app. Try again." -> R.string.couldnt_update_named_app
    "Couldn’t update this item. Try again." -> R.string.couldn_t_update_this_item_try_again
    "Couldn’t use that photo. Choose another image and try again." -> R.string.couldn_t_use_that_photo_choose_another_image_and_abd2ed03
    "Count" -> R.string.count
    "Countdown" -> R.string.countdown
    "Countdown Board" -> R.string.countdown_board
    "Countdown name" -> R.string.countdown_name
    "Countdown timer with custom duration" -> R.string.countdown_timer_with_custom_duration
    "Countdown widget" -> R.string.countdown_widget
    "Counts show active notifications." -> R.string.counts_show_active_notifications
    "Cream" -> R.string.cream
    "Create" -> R.string.create
    "Create a private, everyday, or discovery search profile with your own enabled result sources." -> R.string.create_a_private_everyday_or_discovery_search_pr_f0fb45f2
    "Create another mode to add a schedule" -> R.string.create_another_mode_to_add_a_schedule
    "Create app stack" -> R.string.create_app_stack
    "Create backup" -> R.string.create_backup
    "Create category" -> R.string.create_category
    "Create local-first, private, or discovery search setups. Save, share, and restore your source mix." -> R.string.create_local_first_private_or_discovery_search_s_0e7dfcb8
    "Create mode" -> R.string.create_mode
    "Create readable text, contrast, and touch-target profiles for different moments." -> R.string.create_readable_text_contrast_and_touch_target_p_3734f374
    "Create separate home layouts, docks, and wallpapers, and switch manually or on a weekly schedule." -> R.string.create_separate_home_layouts_docks_and_wallpaper_1432216e
    "Create your own modes in Settings" -> R.string.create_your_own_modes_in_settings
    "Creates an empty profile. Arrange apps yourself, or use guided setup from the welcome card." -> R.string.creates_an_empty_profile_arrange_apps_yourself_or_use_guided
    "Creating your backup…" -> R.string.creating_your_backup
    "Current Wave" -> R.string.current_wave
    "Current city: \$city" -> R.string.weather_current_city
    "Current home mode: \$name. Choose a home mode." -> R.string.current_home_mode_accessibility
    "Current level: %1\$s" -> R.string.tier_current_is
    "Current style" -> R.string.current_style
    "Current temperature, forecast, humidity, and wind" -> R.string.current_temperature_forecast_humidity_and_wind
    "Current version and release notes" -> R.string.current_version_and_release_notes
    "Cursive" -> R.string.cursive
    "Custom font across KabirUI" -> R.string.custom_font_across_kabirui
    "Custom photo" -> R.string.custom_photo_label
    "Customize" -> R.string.customize
    "Customize \$app" -> R.string.customize_named_app_title
    "Customize clock display and weather." -> R.string.customize_clock_display_and_weather
    "Customize icon shape, size, labels, and badges." -> R.string.customize_icon_shape_size_labels_and_badges
    "DAILY PICKS" -> R.string.daily_picks
    "Daily Check-in" -> R.string.daily_check_in
    "Daily Orbit" -> R.string.daily_orbit
    "Daily apps and widgets" -> R.string.daily_apps_and_widgets
    "Daily check-offs and streaks" -> R.string.daily_check_offs_and_streaks
    "Daily mode" -> R.string.daily_mode
    "Daily picks" -> R.string.daily_picks_2
    "Daily priorities" -> R.string.daily_priorities
    "Date & time" -> R.string.date_time
    "Date Column" -> R.string.date_column
    "Date format" -> R.string.date_format
    "Date · YYYY-MM-DD" -> R.string.date_yyyy_mm_dd
    "Date Â· YYYY-MM-DD" -> R.string.date_yyyy_mm_dd
    "Dates" -> R.string.dates
    "Dates you want to keep in view." -> R.string.dates_you_want_to_keep_in_view
    "Daymark" -> R.string.daymark
    "Days" -> R.string.days
    "Days, hours, and minutes until a date" -> R.string.days_hours_and_minutes_until_a_date
    "Default apps" -> R.string.default_apps
    "Default home app" -> R.string.settings_launcher
    "Default icon" -> R.string.default_icon_label
    "Default score %1\$d / 1000" -> R.string.tier_score_default
    "Default topic" -> R.string.default_topic
    "Delete" -> R.string.delete
    "Delete \$name" -> R.string.delete_named_category
    "Delete \$name?" -> R.string.delete_named_category_question
    "Describe what happened before sending." -> R.string.feedback_empty_bug_error
    "Design review" -> R.string.design_review
    "Detail size" -> R.string.detail_size
    "Details" -> R.string.details
    "Device battery trio" -> R.string.device_battery_trio
    "Device settings" -> R.string.device_settings
    "Devices" -> R.string.devices
    "Dictate note" -> R.string.dictate_note
    "Digital" -> R.string.digital
    "Discover" -> R.string.discover
    "Dismiss app drawer" -> R.string.dismiss_app_drawer
    "Dismiss release notes" -> R.string.dismiss_release_notes
    "Dismiss update" -> R.string.dismiss_update
    "Display" -> R.string.display
    "Display name" -> R.string.display_name
    "Dock" -> R.string.dock
    "Dock spot \$number" -> R.string.setup_dock_spot
    "Dock stays while editing, remove with ×, and a Wallpaper · Widgets · Apps · Settings tray." -> R.string.dock_stays_while_editing_remove_with_x
    "Done" -> R.string.done
    "Done for today" -> R.string.done_for_today
    else -> null
}

@StringRes
private fun englishStringIdPart6(english: String): Int? = when (english) {
    "Dot" -> R.string.dot
    "Dot Matrix" -> R.string.dot_matrix
    "Double Orbit" -> R.string.double_orbit
    "Double tap empty space" -> R.string.double_tap_empty_space
    "Double-tap or swipe down for Quick Search." -> R.string.double_tap_or_swipe_down_for_quick_search
    "Double-tap to edit and swipe up for the drawer." -> R.string.double_tap_to_edit_and_swipe_up_for_the_drawer
    "Double-tap, swipe down, swipe up" -> R.string.settings_preset_gestures_sub
    "Drag the preview to reframe" -> R.string.drag_the_preview_to_reframe
    "Drawer layout and categories are shared across all Home Modes." -> R.string.drawer_layout_and_categories_are_shared_across_all_home_mode
    "Drink water" -> R.string.drink_water
    "Drizzle" -> R.string.drizzle
    "Duplicate KabirUI feature IDs" -> R.string.duplicate_kabirui_feature_ids
    "Dusk" -> R.string.dusk
    "E" -> R.string.e
    "EEE, MMM d" -> R.string.eee_mmm_d
    "EEE, MMMM d" -> R.string.eee_mmmm_d
    "EEE, d MMM" -> R.string.eee_d_mmm
    "EEE, dd MMM yyyy HH:mm:ss zzz" -> R.string.eee_dd_mmm_yyyy_hh_mm_ss_zzz
    "EEEE, MMM d" -> R.string.eeee_mmm_d
    "EXAMPLE PREVIEW" -> R.string.example_preview
    "Each mode keeps its own pages, dock, wallpaper, and icons. Drawer and Adaptive Home stay shared across modes." -> R.string.each_mode_keeps_its_own_pages_dock_wallpaper_and_icons_drawe
    "Each mode keeps its own pages, dock, wallpaper, and icons. The app drawer stays shared across modes." -> R.string.each_mode_keeps_its_own_pages_dock_wallpaper_and_icons_drawe
    "Each step from 1 to 1000 changes motion speed, glass opacity, blur strength, and frost. Pick Low, Med, or High above, then fine-tune here." -> R.string.tier_score_fine_hint
    "Earbuds" -> R.string.earbuds
    "Edge Notes" -> R.string.edge_notes
    "Edit" -> R.string.edit
    "Edit bar labels" -> R.string.settings_edit_tray_labels
    "Edit folder" -> R.string.edit_folder
    "Edit friendly" -> R.string.edit_friendly
    "Edit home" -> R.string.edit_home
    "Edit widget" -> R.string.edit_widget
    "Editorial" -> R.string.editorial
    "Enable" -> R.string.enable
    "Enable Google News in KabirUI Market for headlines beside home." -> R.string.enable_google_news_in_kabirui_market_for_headlines_beside_ho
    "Enable Google News in Settings to show headlines beside Home." -> R.string.google_news_settings_hint
    "Enable Usage Access" -> R.string.enable_usage_access
    "Enable Usage Access in Android settings to show most used apps." -> R.string.enable_usage_access_in_android_settings_to_show_40436ffe
    "Enable features or add shortcuts whenever you want. Open KabirUI Market later from KabirUI apps in your app drawer." -> R.string.enable_features_or_add_shortcuts_whenever_you_want_open_kabi
    "Enable notification access" -> R.string.notification_access_enable
    "Enable notification access to show and control playback." -> R.string.enable_notification_access_to_show_and_control_playback
    "Enable usage access" -> R.string.enable_usage_access_2
    "Enabled" -> R.string.enabled
    "Enables separate home profiles you can switch or schedule. Drawer stays shared." -> R.string.enables_separate_home_profiles_you_can_switch_or_73328a5f
    "Enables the Google News page to the left of home. Choose a default topic anytime from this feature." -> R.string.enables_the_google_news_page_to_the_left_of_home_6c284537
    "Encode failed" -> R.string.encode_failed
    "Energy Beads" -> R.string.energy_beads
    "Enter a city" -> R.string.enter_a_city
    "Enter a name for this category." -> R.string.enter_a_name_for_this_category
    "Enter a valid web address." -> R.string.enter_a_valid_web_address
    "Entertainment" -> R.string.news_topic_entertainment
    "Evening" -> R.string.evening
    "Evening mode" -> R.string.evening_mode
    "Everyday" -> R.string.everyday
    "Everyday essentials" -> R.string.everyday_essentials
    "Everyday stays your fallback" -> R.string.everyday_stays_your_fallback
    "Everyday · 6 sources" -> R.string.everyday_6_sources
    "Example" -> R.string.motion_example_label
    "Example content" -> R.string.example_content
    "Example preview" -> R.string.example_preview_2
    "Example suggestion" -> R.string.example_suggestion
    "Explore" -> R.string.explore
    "Explore anytime" -> R.string.explore_anytime
    "Explore built-in KabirUI features and shortcuts for your home screen." -> R.string.explore_built_in_kabirui_features_and_shortcuts_for_your_hom
    "Explore features" -> R.string.explore_features
    "Explore features for your home screen." -> R.string.explore_features_for_your_home_screen
    "Explore wallpapers for your home screen" -> R.string.explore_wallpapers_for_your_home_screen
    "Export styles" -> R.string.export_styles
    "Expressive" -> R.string.expressive
    "Extra Home Modes and their schedules. Your current screen stays as Everyday mode." -> R.string.extra_home_modes_and_their_schedules_your_curren_f231a81b
    "Extra readable" -> R.string.extra_readable
    "F" -> R.string.f
    "Fahrenheit (°F)" -> R.string.fahrenheit_f
    "Fahrenheit (Â°F)" -> R.string.fahrenheit_f
    "Failed during \$phase (wallpaperApplied=\$wallpaperApplied)" -> R.string.failed_during_phase_wallpaperapplied_wallpaperapplied
    "Failed while applying wallpaper (wallpaperApplied=\$wallpaperApplied)" -> R.string.failed_while_applying_wallpaper_wallpaperapplied_b7107361
    "Favorites" -> R.string.favorites_2
    "Feature catalog is incomplete" -> R.string.feature_catalog_is_incomplete
    "Feature catalog is too large" -> R.string.feature_catalog_is_too_large
    "Featured" -> R.string.featured
    "Featured first · open All for every face" -> R.string.featured_first_open_all_for_every_face
    "Features" -> R.string.settings_features
    "Features and tools" -> R.string.features_and_tools
    "Feedback" -> R.string.feedback_section_title
    "Feedback and bug reports" -> R.string.feedback_and_bug_reports
    "Feedback is not available right now. Please try again later." -> R.string.feedback_service_unavailable
    "Fewer apps for focus" -> R.string.fewer_apps_for_focus
    "File could not be opened" -> R.string.file_could_not_be_opened
    "Files" -> R.string.files
    "Filter and favorite the collection" -> R.string.filter_and_favorite_the_collection
    "Filter appsâ¦" -> R.string.filter_apps
    "Filter apps…" -> R.string.filter_apps
    "Find a widget" -> R.string.find_a_widget
    "Find contacts to call or message" -> R.string.find_contacts_to_call_or_message
    "Finding apps…" -> R.string.finding_apps
    "Finding your apps…" -> R.string.finding_your_apps
    "Finish setup" -> R.string.finish_setup
    "Finish today" -> R.string.finish_today
    "Fit more shortcuts with a 5 × 7 grid." -> R.string.fit_more_shortcuts_with_a_5_7_grid
    "Flip Tiles" -> R.string.flip_tiles
    "Float" -> R.string.str_float
    else -> null
}

@StringRes
private fun englishStringIdPart7(english: String): Int? = when (english) {
    "Focus" -> R.string.focus
    "Focus Sessions" -> R.string.focus_sessions
    "Focus mode" -> R.string.focus_mode
    "Focus sessions" -> R.string.focus_sessions_2
    "Focus sessions widget" -> R.string.focus_sessions_widget
    "Focus timer" -> R.string.focus_timer
    "Fog" -> R.string.fog
    "Folder" -> R.string.folder
    "Folder name" -> R.string.folder_name
    "Folders included in file search" -> R.string.folders_included_in_file_search
    "Follow KabirUI" -> R.string.follow_kabirui
    "Follow active player" -> R.string.follow_active_player
    "Font" -> R.string.settings_font
    "For you" -> R.string.news_topic_for_you
    "For you  ·  Tech  ·  World" -> R.string.for_you_tech_world
    "For you  Â·  Tech  Â·  World" -> R.string.for_you_tech_world
    "Four Point Ring" -> R.string.four_point_ring
    "Framing" -> R.string.framing
    "Free placement" -> R.string.free_placement
    "From home" -> R.string.intro_search_label
    "Frosted" -> R.string.frosted_label
    "Full" -> R.string.battery_status_full
    "Full Ring" -> R.string.full_ring
    "Fully charged" -> R.string.fully_charged
    "GESTURE PROFILES" -> R.string.gesture_profiles
    "Gallery" -> R.string.gallery
    "Gauge Arc" -> R.string.gauge_arc
    "Geist Sans, black surfaces, and white controls give the launcher a consistent look." -> R.string.geist_sans_black_surfaces_and_white_controls_giv_146c881a
    "Gentle" -> R.string.gentle
    "Gesture styles" -> R.string.gesture_styles
    "Gestures" -> R.string.settings_gestures
    "Get started â" -> R.string.get_started
    "Give this profile a name." -> R.string.give_this_profile_a_name
    "Glacier" -> R.string.glacier
    "Glass Capsule" -> R.string.glass_capsule
    "Glass Chips" -> R.string.glass_chips
    "Go for a walk" -> R.string.go_for_a_walk
    "Gold" -> R.string.gold
    "Google News" -> R.string.google_news
    "Google News beside home" -> R.string.google_news_beside_home
    "Google search suggestion" -> R.string.google_search_suggestion
    "Got it" -> R.string.got_it
    "Grid" -> R.string.grid
    "Grid or list, density, and sort order" -> R.string.settings_preset_drawer_sub
    "Grid size, free placement, accent, and lock" -> R.string.settings_home_layout_sub
    "Group several apps in one app-open routine" -> R.string.group_several_apps_in_one_app_open_routine
    "Group the apps you use for school, work, or a project." -> R.string.group_the_apps_you_use_for_school_work_or_a_project
    "Groups camera, photo, music, and video apps." -> R.string.groups_camera_photo_music_and_video_apps
    "H" -> R.string.h
    "HH" -> R.string.hh
    "HOUR" -> R.string.clock_face_hour
    "Habit Tracker" -> R.string.habit_tracker
    "Habits" -> R.string.habits
    "Halo" -> R.string.halo
    "Halo Calendar" -> R.string.halo_calendar
    "Halo Focus" -> R.string.halo_focus
    "Halo Pulse" -> R.string.halo_pulse
    "Hands-off" -> R.string.hands_off
    "Headlines beside home" -> R.string.headlines_beside_home
    "Headlines page beside home" -> R.string.settings_google_news_sub
    "Hidden" -> R.string.hidden
    "Hidden apps" -> R.string.hidden_apps
    "Hidden apps are locked" -> R.string.hidden_apps_are_locked
    "Hidden apps stay out of your regular app list." -> R.string.hidden_apps_stay_out_of_your_regular_app_list
    "Hidden apps stayed locked." -> R.string.hidden_apps_stayed_locked
    "Hide" -> R.string.hide
    "Hide Now" -> R.string.hide_now
    "Hide Now from home" -> R.string.hide_now_from_home
    "Hide app" -> R.string.hide_app
    "Hide search" -> R.string.hide_search
    "Hide selected" -> R.string.hide_selected
    "High contrast" -> R.string.high_contrast
    "Higher contrast" -> R.string.higher_contrast
    "Hold an app and tap Customize to rename its label." -> R.string.hold_an_app_and_tap_customize_to_rename_its_label
    "Hold and drag icons to move them" -> R.string.hold_and_drag_icons_to_move_them
    "Home" -> R.string.home
    "Home Modes" -> R.string.settings_home_modes
    "Home edit that feels like One UI" -> R.string.home_edit_that_feels_like_one_ui
    "Home feature" -> R.string.home_feature
    "Home features" -> R.string.home_features
    "Home grid" -> R.string.settings_preset_home
    "Home layout" -> R.string.home_layout
    "Home layout preview with app icons moving into place" -> R.string.home_layout_preview_with_app_icons_moving_into_place
    "Home layout styles" -> R.string.home_layout_styles
    "Home mode" -> R.string.home_mode_label
    "Home pages" -> R.string.home_pages
    "Home pages and the drawer move at a steady pace." -> R.string.home_pages_and_the_drawer_move_at_a_steady_pace
    "Home screen" -> R.string.home_screen
    "Home screen preview" -> R.string.home_screen_preview
    "Home setup did not finish. Your choices are saved; tap Finish to retry." -> R.string.home_setup_did_not_finish_your_choices_are_saved_72f9e85d
    "Home spot \$number" -> R.string.setup_home_spot
    "HomeSetup" -> R.string.homesetup
    "Horizon Glow" -> R.string.horizon_glow
    "Horizon Line" -> R.string.horizon_line
    "Hourly forecast unavailable" -> R.string.hourly_forecast_unavailable
    "How fast things move, or turn motion down" -> R.string.settings_animations_sub
    "How is KabirUI 6 working for you?" -> R.string.feedback_rating_prompt
    "How the app handles your information and permissions." -> R.string.how_the_app_handles_your_information_and_permissions
    "How the app list looks and what stays hidden" -> R.string.settings_app_drawer_sub
    "Humidity" -> R.string.humidity
    else -> null
}

@StringRes
private fun englishStringIdPart8(english: String): Int? = when (english) {
    "I agree to the \$title" -> R.string.i_agree_to_the_title
    "Icon pack" -> R.string.icon_pack
    "Icon shape" -> R.string.icon_shape
    "Icon size" -> R.string.icon_size
    "Icon size: \$percent%" -> R.string.icon_size_percent_label
    "Icon style" -> R.string.icon_style
    "Icon styles" -> R.string.icon_styles
    "Icons" -> R.string.icons
    "Ideas for the weekend" -> R.string.ideas_for_the_weekend
    "Image size" -> R.string.image_size
    "Import styles" -> R.string.import_styles
    "Important update: v" -> R.string.important_update_v
    "Imported \$added new · \$replaced replaced · \$skipped skipped" -> R.string.style_pack_import_summary
    "In Android settings" -> R.string.in_android_settings
    "In Settings" -> R.string.in_settings
    "In drawer" -> R.string.in_drawer
    "In use now" -> R.string.mode_in_use
    "In your drawer" -> R.string.in_your_drawer
    "Included with KabirUI · no separate download" -> R.string.included_with_kabirui_no_separate_download
    "Included with KabirUI Â· no separate download" -> R.string.included_with_kabirui_no_separate_download
    "Increase button and row height" -> R.string.increase_button_and_row_height
    "Increase touch target sizes" -> R.string.increase_touch_target_sizes
    "Indexing…" -> R.string.indexing
    "Inherit" -> R.string.inherit
    "Instagram" -> R.string.instagram
    "Invalid KabirUI feature preview host" -> R.string.invalid_kabirui_feature_preview_host
    "It also removes \$count widgets." -> R.string.home_mode_removed_widgets
    "Jump to \$letter apps" -> R.string.jump_to_letter_apps
    "Jump to letter" -> R.string.jump_to_letter
    "Just now" -> R.string.just_now
    "KABIRUI APPS" -> R.string.kabirui_apps
    "Kabir Optimized Widgets" -> R.string.kabir_optimized_widgets
    "Kabir set" -> R.string.kabir_set
    "Kabir set first · open All for every face" -> R.string.featured_first_open_all_for_every_face
    "KabirUI" -> R.string.kabirui
    "KabirUI 12:45" -> R.string.kabirui_12_45
    "KabirUI 6" -> R.string.app_name
    "KabirUI Browser removed" -> R.string.kabirui_browser_removed
    "KabirUI Market" -> R.string.kabirui_market
    "KabirUI Settings" -> R.string.kabirui_settings
    "KabirUI apps" -> R.string.kabirui_apps_2
    "KabirUI backup.zip" -> R.string.kabirui_backup_zip
    "KabirUI couldn’t create the backup." -> R.string.kabirui_couldn_t_create_the_backup
    "KabirUI couldn’t open the backup location." -> R.string.kabirui_couldn_t_open_the_backup_location
    "KabirUI couldn’t restore that backup." -> R.string.kabirui_couldn_t_restore_that_backup
    "KabirUI home screen with a clock and app icons on a Dusk wallpaper." -> R.string.welcome_image_cd
    "KabirUI isn’t your default Home app yet. Choose it in Android’s Home app settings to continue." -> R.string.kabirui_isn_t_your_default_home_app_yet_choose_i_4f73beb9
    "KabirUI looks at this phone's RAM, CPU, and display, then recommends Low, Med, or High. Change it anytime in Settings." -> R.string.tier_how_it_works_short
    "KabirUI uses Low, Med, or High for this phone. They set motion, glass, drawer blur, frosted search, and wallpaper defaults. Your score from 1 to 1000 fine-tunes every step — 99 feels different from 102." -> R.string.tier_how_it_works_long
    "KabirUI's familiar everyday motion." -> R.string.kabirui_s_familiar_everyday_motion
    "KabirUI-\$id-styles.json" -> R.string.kabirui_id_styles_json
    "KabirUI/1.0 (Android)" -> R.string.kabirui_1_0_android
    "KabirUI/3.1 (Android)" -> R.string.kabirui_3_1_android
    "KabirUIMarket" -> R.string.kabiruimarket
    "KabirUI’s default continuous corners with slightly larger icons." -> R.string.kabirui_s_default_continuous_corners_with_slight_a01b7c28
    "Kabir_Launcher_\$clean.jpg" -> R.string.kabir_launcher_clean_jpg
    "Keep a private, on-device profile" -> R.string.keep_a_private_on_device_profile
    "Keep a simple on-device streak" -> R.string.keep_a_simple_on_device_streak
    "Keep a small routine going, day by day." -> R.string.keep_a_small_routine_going_day_by_day
    "Keep an important date close and see how soon it arrives." -> R.string.keep_an_important_date_close_and_see_how_soon_it_arrives
    "Keep current" -> R.string.keep_current
    "Keep current wallpaper" -> R.string.setup_keep_current_wallpaper
    "Keep custom categories and assignments" -> R.string.keep_custom_categories_and_assignments
    "Keep enabled" -> R.string.keep_enabled
    "Keep frequently used replies, addresses, and other text on-device, then copy any snippet with one tap." -> R.string.keep_frequently_used_replies_addresses_and_other_93862d8c
    "Keep group names and order on this device" -> R.string.keep_group_names_and_order_on_this_device
    "Keep important dates in view" -> R.string.keep_important_dates_in_view
    "Keep it close to home" -> R.string.keep_it_close_to_home
    "Keep it in Favorites." -> R.string.keep_it_in_favorites
    "Keep local apps and device settings at the top." -> R.string.keep_local_apps_and_device_settings_at_the_top
    "Keep reusable text close by" -> R.string.keep_reusable_text_close_by
    "Keep several important dates in view" -> R.string.keep_several_important_dates_in_view
    "Keep shortcut" -> R.string.keep_shortcut
    "Keep the bug description within 2,000 characters." -> R.string.feedback_too_long_description
    "Keep the home airy with a 4 × 5 grid and lavender accent." -> R.string.keep_the_home_airy_with_a_4_5_grid_and_lavender_accent
    "Keep the steps within 2,000 characters." -> R.string.feedback_too_long_steps
    "Keep useful app groups together" -> R.string.keep_useful_app_groups_together
    "Keep useful destinations in one place" -> R.string.keep_useful_destinations_in_one_place
    "Keep work apps on one home screen and weekend apps on another. Each can have its own layout and wallpaper." -> R.string.mode_explainer
    "Keep your comment within 1,200 characters." -> R.string.feedback_too_long_comment
    "Keep your list on this device" -> R.string.keep_your_list_on_this_device
    "Keeps chat and social apps near Phone and Messages." -> R.string.keeps_chat_and_social_apps_near_phone_and_messages
    "Keyboard" -> R.string.keyboard
    "Ko-fi tips are optional and don't unlock extra features." -> R.string.ko_fi_tips_are_optional_and_dont_unlock_extra_features
    "LIVE PREVIEW · APP DRAWER" -> R.string.live_preview_app_drawer
    "LIVE PREVIEW Â· APP DRAWER" -> R.string.live_preview_app_drawer
    "LOCAL / 01" -> R.string.local_01
    "LOCAL TIME" -> R.string.local_time
    "Label size" -> R.string.label_size
    "Language" -> R.string.settings_language
    "Language options" -> R.string.language_options
    "Languages marked Partial may still contain untranslated or unreviewed text." -> R.string.language_beta_notice
    "Large" -> R.string.large
    "Large icons" -> R.string.large_icons
    "Large text" -> R.string.large_text
    "Large text · 120%" -> R.string.large_text_120
    "Larger icons and more readable app names." -> R.string.larger_icons_and_more_readable_app_names
    "Larger interface text and easier-to-hit controls." -> R.string.larger_interface_text_and_easier_to_hit_controls
    "Larger text, stronger contrast, bigger taps" -> R.string.settings_accessibility_sub
    "Larger touch targets" -> R.string.larger_touch_targets
    else -> null
}

@StringRes
private fun englishStringIdPart9(english: String): Int? = when (english) {
    "Later" -> R.string.later
    "Lattice Time" -> R.string.lattice_time
    "Launch a group one app at a time" -> R.string.launch_a_group_one_app_at_a_time
    "Launcher font" -> R.string.launcher_font
    "Launcher language" -> R.string.settings_language_subtitle
    "Launcher text size" -> R.string.launcher_text_size
    "Lavender" -> R.string.lavender
    "Layout" -> R.string.layout
    "Layout studio" -> R.string.layout_studio
    "Leading zero" -> R.string.leading_zero
    "Leaf Cell" -> R.string.leaf_cell
    "Leave a star rating or report a problem from this screen." -> R.string.leave_a_star_rating_or_report_a_problem_from_this_screen
    "Left" -> R.string.left_2
    "Less" -> R.string.effects_less
    "Lilac" -> R.string.lilac
    "Line spacing" -> R.string.line_spacing
    "Line spacing: \$value" -> R.string.clock_line_spacing_value
    "Link Board" -> R.string.link_board
    "Links" -> R.string.links
    "Links from Search and Google News open in your system browser. Old browser drawer pins are cleared." -> R.string.links_from_search_and_google_news_open_in_your_s_2b88bced
    "Liquid Core" -> R.string.liquid_core
    "Liquid Wave" -> R.string.liquid_wave
    "List" -> R.string.list
    "Live charge and charging status" -> R.string.live_charge_and_charging_status
    "Loading \$titleâ¦" -> R.string.loading_title
    "Loading \$title…" -> R.string.loading_title
    "Loading storiesâ¦" -> R.string.loading_stories
    "Loading stories…" -> R.string.loading_stories
    "Loading weather…" -> R.string.loading_weather
    "Loading widgetsâ¦" -> R.string.loading_widgets
    "Loading widgets…" -> R.string.loading_widgets
    "Local Time" -> R.string.local_time_2
    "Location" -> R.string.location
    "Lock layout" -> R.string.lock_layout
    "Long-press an empty area on the home screen to edit it." -> R.string.long_press_an_empty_area_on_the_home_screen_to_edit_it
    "Longer, more expressive movement." -> R.string.longer_more_expressive_movement
    "Look" -> R.string.settings_section_look
    "Look & feel" -> R.string.look_feel
    "Look presets" -> R.string.settings_style_studios
    "Low battery" -> R.string.battery_status_low
    "Lower opacity lets more of your wallpaper show through." -> R.string.lower_opacity_lets_more_of_your_wallpaper_show_through
    "M" -> R.string.m
    "MIN" -> R.string.clock_face_minute
    "MOTION STUDIO" -> R.string.motion_studio
    "Make KabirUI easier to use" -> R.string.make_kabirui_easier_to_use
    "Make KabirUI your home, or replay setup" -> R.string.settings_launcher_sub
    "Make a home layout from flexible presets, then save, switch, copy, or move your styles between devices." -> R.string.make_a_home_layout_from_flexible_presets_then_sa_43d4b335
    "Make a home widget that fits how you use it." -> R.string.make_a_home_widget_that_fits_how_you_use_it
    "Make a small daily plan" -> R.string.make_a_small_daily_plan
    "Make app icons yours" -> R.string.make_app_icons_yours
    "Make room on your home screen before resizing." -> R.string.make_room_on_your_home_screen_before_resizing
    "Make swipes work your way" -> R.string.make_swipes_work_your_way
    "Manage \$label" -> R.string.manage_label
    "Manage \$name widget" -> R.string.manage_named_widget_title
    "Manage Usage Access" -> R.string.manage_usage_access
    "Manage categories" -> R.string.manage_categories
    "Manage in KabirUI Market" -> R.string.manage_in_kabirui_market
    "Manage in Settings" -> R.string.manage_in_settings
    "Manage modes" -> R.string.manage_modes
    "Manage notification access" -> R.string.notification_access_manage
    "Manage the content on your home screen." -> R.string.manage_the_content_on_your_home_screen
    "Manage usage access" -> R.string.manage_usage_access_2
    "Map double-tap and home swipes" -> R.string.map_double_tap_and_home_swipes
    "Marker Rail" -> R.string.marker_rail
    "Marker Strip" -> R.string.marker_strip
    "Markets steady as tech leads" -> R.string.markets_steady_as_tech_leads
    "Markets steady as tech leads gains" -> R.string.markets_steady_as_tech_leads_gains
    "Match colors to your wallpaper" -> R.string.match_colors_to_your_wallpaper
    "Match your phone language when available" -> R.string.language_system_default_detail
    "Matched to this phone" -> R.string.tier_matched_to_this_phone
    "Matrix Meter" -> R.string.matrix_meter
    "Mauve" -> R.string.mauve
    "Maximum of \$count modes reached" -> R.string.home_modes_limit_reached
    "Media and entertainment" -> R.string.media_and_entertainment
    "Media playback controls and album art" -> R.string.media_playback_controls_and_album_art
    "Message" -> R.string.message_3
    "Messages" -> R.string.messages
    "Minimal" -> R.string.minimal
    "Minimal Dot" -> R.string.minimal_dot
    "Minimal labels" -> R.string.studio_minimal_labels
    "Minimal luminous halo" -> R.string.minimal_luminous_halo
    "Mint" -> R.string.mint
    "Minute Path" -> R.string.minute_path
    "Minute Ring" -> R.string.minute_ring
    "Minute Sweep" -> R.string.minute_sweep
    "Mixed by category" -> R.string.mixed_by_category
    "Mode name" -> R.string.mode_name
    "Modern soft corners, like One UI icons." -> R.string.modern_soft_corners_like_one_ui_icons
    "Modes are separate home layouts you can switch or schedule." -> R.string.modes_are_separate_home_layouts_you_can_switch_o_b2632a7b
    "Mono" -> R.string.mono
    "Mono Stack" -> R.string.mono_stack
    "Mono Terminal" -> R.string.mono_terminal
    "Monospace" -> R.string.monospace
    "Moon Empire" -> R.string.moon_empire
    "Moon Phase" -> R.string.moon_phase
    "Moonwell" -> R.string.moonwell
    "More" -> R.string.effects_more
    "More room" -> R.string.more_room
    "More room  ·  5 × 7" -> R.string.more_room_5_7
    "Most used" -> R.string.most_used
    else -> null
}

@StringRes
private fun englishStringIdPart10(english: String): Int? = when (english) {
    "Most used apps" -> R.string.most_used_apps
    "Most used row" -> R.string.most_used_row
    "Most used stays on this phone" -> R.string.most_used_stays_on_this_phone
    "Motion" -> R.string.settings_animations
    "Motion Studio" -> R.string.motion_studio_2
    "Move \$app" -> R.string.move_named_app_title
    "Move \$count apps" -> R.string.drawer_move_apps_count
    "Move \$name earlier" -> R.string.move_named_category_earlier
    "Move \$name later" -> R.string.move_named_category_later
    "Move and resize home items without grid snapping." -> R.string.move_and_resize_home_items_without_grid_snapping
    "Move or resize" -> R.string.move_or_resize
    "Move to app category" -> R.string.move_to_app_category
    "Move to category" -> R.string.move_to_category
    "Movement distance" -> R.string.movement_distance
    "Multiple home layouts and schedules" -> R.string.multiple_home_layouts_and_schedules
    "Music" -> R.string.music
    "Music widget" -> R.string.music_widget
    "Music, notes, timers, dates, weather, and shortcuts" -> R.string.music_notes_timers_dates_weather_and_shortcuts
    "N" -> R.string.n
    "N/A" -> R.string.n_a
    "NE" -> R.string.ne
    "NEW MODE" -> R.string.new_mode
    "NW" -> R.string.nw
    "Name" -> R.string.name
    "Name (A to Z)" -> R.string.name_a_to_z
    "Name sessions and track completed rounds" -> R.string.name_sessions_and_track_completed_rounds
    "Natural" -> R.string.natural
    "Near-black orbital lines" -> R.string.near_black_orbital_lines
    "New" -> R.string.label_new
    "New \$count" -> R.string.setup_new_count
    "New app group" -> R.string.new_app_group
    "New app stack" -> R.string.new_app_stack
    "New category" -> R.string.new_category
    "New folder" -> R.string.new_folder_title
    "New home mode" -> R.string.new_home_mode
    "New mode" -> R.string.new_mode
    "New note" -> R.string.new_note
    "New snippet" -> R.string.new_snippet
    "News from Google News. Tap a story to read." -> R.string.news_from_google_news_tap_a_story_to_read
    "Next" -> R.string.action_next
    "Next page" -> R.string.next_page
    "Next track" -> R.string.next_track
    "Night Dial" -> R.string.night_dial
    "No KabirUI widgets saved here yet." -> R.string.no_kabirui_widgets_saved_here_yet
    "No always-on settings gear — wallpaper leads until you edit." -> R.string.no_always_on_settings_gear
    "No app widgets found." -> R.string.no_app_widgets_found
    "No app widgets saved here yet." -> R.string.no_app_widgets_saved_here_yet
    "No apps in this category yet." -> R.string.no_apps_in_this_category_yet
    "No apps match this search." -> R.string.no_apps_match_this_search
    "No battery widget" -> R.string.setup_no_battery_widget
    "No cities found. Try including the country." -> R.string.no_cities_found_try_including_the_country
    "No clock" -> R.string.setup_no_clock
    "No compatible icon packs installed." -> R.string.icon_packs_none_installed
    "No contacts match. Try “call Alex” or “text Alex”." -> R.string.no_contacts_match_try_call_alex_or_text_alex
    "No extra permissions needed." -> R.string.no_extra_permissions_needed
    "No favorites yet. Tap the star on any wallpaper to save it." -> R.string.wallpaper_favorites_empty
    "No hidden apps." -> R.string.no_hidden_apps
    "No installed apps are available." -> R.string.no_installed_apps_available
    "No matches" -> R.string.no_matches
    "No matching results" -> R.string.quick_search_no_results
    "No movement; changes appear instantly." -> R.string.no_movement_changes_appear_instantly
    "No music apps found." -> R.string.no_music_apps_found
    "No name, email, or device ID is requested. Reports are kept for up to 12 months. Our hosting provider may process connection details needed to handle requests." -> R.string.feedback_privacy_note
    "No permission prompts for event triggers. App, headphone, unlock, screen, Wi-Fi, battery, and power changes are checked while KabirUI is running. Time routines can run in the background. Wi-Fi names are never read." -> R.string.no_permission_prompts_for_event_triggers_app_hea_f13465d0
    "No permissions needed. Fonts are built into KabirUI." -> R.string.no_permissions_needed_fonts_are_built_into_kabirui
    "No permissions needed. Stories load from Google News over the internet." -> R.string.no_permissions_needed_stories_load_from_google_n_b1467f4a
    "No release notes yet." -> R.string.no_release_notes_yet
    "No schedules yet." -> R.string.no_schedules_yet
    "No settings found" -> R.string.settings_no_results
    "No shortcuts added" -> R.string.no_shortcuts_added
    "No suggestions" -> R.string.no_suggestions
    "No topics selected. Showing general Google News headlines." -> R.string.news_for_you_general_feed_note
    "No wallpapers in this category." -> R.string.wallpaper_category_empty
    "No wallpapers match “\$query”." -> R.string.wallpaper_search_empty
    "No widgets found for that app." -> R.string.no_widgets_found_for_that_app
    "No widgets match that search." -> R.string.no_widgets_match_that_search
    "No widgets match your search." -> R.string.no_widgets_match_your_search
    "No widgets saved yet" -> R.string.widget_favorites_empty_title
    "No, I would like to change" -> R.string.tier_change_choice
    "Note" -> R.string.note
    "Notes" -> R.string.notes
    "Notes that stay close" -> R.string.notes_that_stay_close
    "Nothing in KabirUI Market matches â\$queryâ. Try another name or clear your search." -> R.string.nothing_in_kabirui_market_matches_query_try_another_name_or
    "Nothing in KabirUI Market matches “\$query”. Try another name or clear your search." -> R.string.nothing_in_kabirui_market_matches_query_try_another_name_or
    "Nothing saved here yet." -> R.string.nothing_saved_here_yet
    "Nothing saved yet" -> R.string.nothing_saved_yet
    "Notification access" -> R.string.notification_access
    "Notification badges" -> R.string.notification_badges
    "Notifications" -> R.string.notifications
    "Now" -> R.string.now
    "Now strip of suggested apps — not home profiles" -> R.string.settings_adaptive_home_sub
    "Number of recent apps and display style" -> R.string.number_of_recent_apps_and_display_style
    "Numeric" -> R.string.numeric
    "ON DEVICE" -> R.string.on_device
    "Oat milk" -> R.string.oat_milk
    "Ocean" -> R.string.ocean
    "Off" -> R.string.off
    "Olive" -> R.string.olive
    "On my way" -> R.string.on_my_way
    "On my way — see you in ten minutes!" -> R.string.on_my_way_see_you_in_ten_minutes
    else -> null
}

@StringRes
private fun englishStringIdPart11(english: String): Int? = when (english) {
    "On my way. See you soon!" -> R.string.on_my_way_see_you_soon
    "One UI squircle" -> R.string.one_ui_squircle
    "One date to look forward to" -> R.string.one_date_to_look_forward_to
    "One font across KabirUI screens, widgets and app labels." -> R.string.one_font_across_kabirui_screens_widgets_and_app_labels
    "One hand" -> R.string.one_hand
    "Only folders you add here are searched." -> R.string.only_folders_you_add_here_are_searched
    "Open" -> R.string.open
    "Open %1\$s" -> R.string.settings_feature_open
    "Open Adaptive Home suggestions" -> R.string.open_adaptive_home_suggestions
    "Open Features" -> R.string.open_features
    "Open Google News" -> R.string.news_open_google_news
    "Open KabirUI Market" -> R.string.open_kabirui_market
    "Open Nothing X" -> R.string.open_nothing_x
    "Open Wallpaper Market" -> R.string.open_wallpaper_market
    "Open a few apps to get personalized picks here." -> R.string.open_a_few_apps_to_get_personalized_picks_here
    "Open a music app and start playback to use this widget." -> R.string.open_a_music_app_and_start_playback_to_use_this_widget
    "Open a saved website or map" -> R.string.open_a_saved_website_or_map
    "Open animation presets and speed" -> R.string.settings_preset_motion_sub
    "Open app" -> R.string.open_app
    "Open default app settings" -> R.string.open_default_app_settings
    "Open links in your chosen browser" -> R.string.open_links_in_your_chosen_browser
    "Open notification access" -> R.string.open_notification_access
    "Open settings" -> R.string.open_settings
    "Open space" -> R.string.open_space
    "Open space  ·  4 × 5" -> R.string.open_space_4_5
    "Open the app drawer and get to your apps sooner." -> R.string.open_the_app_drawer_and_get_to_your_apps_sooner
    "Open the apps you use together" -> R.string.open_the_apps_you_use_together
    "Open this setting" -> R.string.open_this_setting
    "Open this shortcut from KabirUI apps in the drawer. Removing it leaves your launcher settings and saved profiles in place." -> R.string.open_this_shortcut_from_kabirui_apps_in_the_draw_31e81e1b
    "Opening the app drawer" -> R.string.opening_the_app_drawer
    "Opens Automation controls. Your routines run on this phone and can be paused whenever you want." -> R.string.opens_automation_controls_your_routines_run_on_t_33ba2d9b
    "Opens Universal Font for this feature. Your selected font stays unchanged until you pick another." -> R.string.opens_universal_font_for_this_feature_your_selec_43d1ee9e
    "Opens on this topic when you swipe to Google News." -> R.string.opens_on_this_topic_when_you_swipe_to_google_news
    "Optimized for your phone" -> R.string.tier_for_your_phone
    "Optional features, tools, and shortcuts" -> R.string.settings_kabirui_market_sub
    "Orbit" -> R.string.orbit
    "Orbit Beads" -> R.string.orbit_beads
    "Orbit Calendar" -> R.string.orbit_calendar
    "Orbit Halo" -> R.string.orbit_halo
    "Orbit Meter" -> R.string.orbit_meter
    "Orbit Ring" -> R.string.orbit_ring
    "Orbital Date" -> R.string.orbital_date
    "Organize categories" -> R.string.organize_categories
    "Organize replies, addresses, and prompts" -> R.string.organize_replies_addresses_and_prompts
    "Original" -> R.string.original
    "Other widgets" -> R.string.other_widgets
    "PLAYING" -> R.string.music_playing
    "POWER STATUS" -> R.string.power_status
    "Page 2: What’s new (KabirUI \$version)" -> R.string.setup_whats_new_page
    "Page changes and overlays feel more pronounced." -> R.string.page_changes_and_overlays_feel_more_pronounced
    "Pair double tap and home swipes with the actions you use, and keep profiles for each routine." -> R.string.pair_double_tap_and_home_swipes_with_the_actions_7148fdc5
    "Panels and widgets ease into place gently." -> R.string.panels_and_widgets_ease_into_place_gently
    "Partial" -> R.string.language_beta_label
    "Partly cloudy" -> R.string.partly_cloudy
    "Pause" -> R.string.pause
    "Pause every routine at once" -> R.string.pause_every_routine_at_once
    "Pause or finish without losing your session" -> R.string.pause_or_finish_without_losing_your_session
    "Pause schedule" -> R.string.settings_pause_schedule
    "Paused" -> R.string.settings_schedule_paused
    "Performance" -> R.string.performance
    "Performance level" -> R.string.tier_experience_title
    "Performance score %1\$d / 1000" -> R.string.tier_score_line
    "Performance score is 1 — static. Your preset is saved for when motion is enabled." -> R.string.performance_score_is_1_static_your_preset_is_sav_3f7920e6
    "Permissions are only requested when you use a feature that needs them." -> R.string.permissions_are_only_requested_when_you_use_a_fe_bb4d281d
    "Personal KabirUI setup" -> R.string.personal_kabirui_setup
    "Phone" -> R.string.phone
    "Phone and Messages first, then sorted by name." -> R.string.phone_and_messages_first_then_sorted_by_name
    "Phone and Messages first, then the apps you picked." -> R.string.phone_and_messages_first_then_the_apps_you_picked
    "Phone and Messages stay in the first two spots." -> R.string.phone_and_messages_stay_in_the_first_two_spots
    "Phone battery" -> R.string.phone_battery
    "Phone charge is live. Watch and earbud charge appears when a paired device shares it. Check support in widget settings." -> R.string.phone_charge_is_live_watch_and_earbud_charge_appears_when_a
    "Phone charge updates from Android. A watch or earbuds level appears when the connected device shares it with your phone." -> R.string.phone_charge_updates_from_android_a_watch_or_earbuds_level_a
    "Phone preview and performance slider" -> R.string.changelog_phone_performance_title
    "Phone · watch · earbuds" -> R.string.phone_watch_earbuds
    "Phone Â· watch Â· earbuds" -> R.string.phone_watch_earbuds
    "Phone, watch, and earbuds together" -> R.string.phone_watch_and_earbuds_together
    "Phone, watch, and earbuds together." -> R.string.phone_watch_and_earbuds_together_2
    "Photos and media" -> R.string.photos_and_media
    "Pick KabirUI and tap Always if prompted." -> R.string.pick_kabirui_and_tap_always_if_prompted
    "Pick a battery style, or turn it off." -> R.string.pick_a_battery_style_or_turn_it_off
    "Pick a built-in typeface" -> R.string.pick_a_built_in_typeface
    "Pick a city for this weather widget." -> R.string.pick_a_city_for_this_weather_widget
    "Pick a clock style, or turn it off." -> R.string.pick_a_clock_style_or_turn_it_off
    "Pick a date and time." -> R.string.pick_a_date_and_time
    "Pick a few apps above for better cold-start suggestions." -> R.string.pick_a_few_apps_above_for_better_cold_start_suggestions
    "Pick a few priorities, check them off as you go, and keep a low-pressure daily streak on your device." -> R.string.pick_a_few_priorities_check_them_off_as_you_go_a_1ca3185d
    "Pick a scene, personal photo, or favorites" -> R.string.settings_wallpapers_sub
    "Pick from five preset layouts." -> R.string.pick_from_five_preset_layouts
    "Pick from ten motion presets, preview how each feels, and tune launcher transitions while honoring your device’s performance and reduced-motion settings." -> R.string.pick_from_ten_motion_presets_preview_how_each_fe_c2e9ddfd
    "Pick spots for your apps, or use a preset layout." -> R.string.pick_spots_for_your_apps_or_use_a_preset_layout
    "Pick the apps you want here. You can arrange the home screen later." -> R.string.home_mode_apps_help
    "Pick what you want to style. You can save a look to use again." -> R.string.settings_presets_intro
    "Pick your apps" -> R.string.pick_your_apps
    "Pick your apps, widgets, and wallpaper." -> R.string.pick_your_apps_widgets_and_wallpaper
    "Pick your most-used apps" -> R.string.pick_your_most_used_apps
    "Picked \$count apps. You can review them next." -> R.string.picked_apps_review_next
    "Pill Bar" -> R.string.pill_bar
    "Pin" -> R.string.pin
    "Pine glass" -> R.string.pine_glass
    "Pine glass chrome on clock and battery faces, Clear face and Pine glass defaults, continuous folders, and style pickers that match home." -> R.string.pine_glass_chrome_continuous_squircle
    else -> null
}

@StringRes
private fun englishStringIdPart12(english: String): Int? = when (english) {
    "Pine glass chrome, continuous squircle icons, bubble folders, and matching widget frames." -> R.string.pine_glass_chrome_continuous_squircle
    "Pinned" -> R.string.pinned
    "Pinned notes within reach" -> R.string.pinned_notes_within_reach
    "Pixel Meter" -> R.string.pixel_meter
    "Place" -> R.string.place
    "Place items anywhere without snapping to the grid." -> R.string.place_items_anywhere_without_snapping_to_the_grid
    "Place web suggestions first and keep every source enabled." -> R.string.place_web_suggestions_first_and_keep_every_sourc_42a2da34
    "Places to visit" -> R.string.places_to_visit
    "Play" -> R.string.play_3
    "Play Store" -> R.string.play_store
    "Playback progress" -> R.string.playback_progress
    "Player" -> R.string.player
    "Please enable notification access" -> R.string.notification_access_enable_prompt
    "Please review and agree to both documents to use KabirUI." -> R.string.please_review_and_agree_to_both_documents_to_use_kabirui
    "Please wait before sending another report." -> R.string.feedback_rate_limited
    "Power" -> R.string.power
    "Power Cell" -> R.string.power_cell
    "Power Dock" -> R.string.power_dock
    "Power Ladder" -> R.string.power_ladder
    "Power Sweep" -> R.string.power_sweep
    "Preparing wallpaper…" -> R.string.preparing_wallpaper
    "Prevent accidental changes on your home screen" -> R.string.prevent_accidental_changes_on_your_home_screen
    "Preview" -> R.string.preview
    "Preview \$name home" -> R.string.preview_name_home
    "Preview available after adding" -> R.string.preview_available_after_adding
    "Preview before applying" -> R.string.preview_before_applying
    "Preview isnât available" -> R.string.preview_isn_t_available
    "Preview isn’t available" -> R.string.preview_isn_t_available
    "Preview modes" -> R.string.preview_modes
    "Preview only. Your home screen shows your actual battery level." -> R.string.preview_only_your_home_screen_shows_your_actual_battery_leve
    "Preview unavailable" -> R.string.preview_unavailable
    "Previous style restored" -> R.string.previous_style_restored
    "Previous track" -> R.string.previous_track
    "Prism Bar" -> R.string.prism_bar
    "Privacy" -> R.string.privacy
    "Privacy Policy" -> R.string.privacy_policy
    "Private" -> R.string.str_private
    "Private · offline" -> R.string.private_offline
    "Profiles for work, study, or downtime." -> R.string.profiles_for_work_study_or_downtime
    "Protect hidden apps" -> R.string.protect_hidden_apps
    "Pulse Dots" -> R.string.pulse_dots
    "Pulse Index" -> R.string.pulse_index
    "Pulse Ladder" -> R.string.pulse_ladder
    "Pulse Line" -> R.string.pulse_line
    "Pulse Track" -> R.string.pulse_track
    "Put newly installed apps at the top." -> R.string.put_newly_installed_apps_at_the_top
    "QUICK SEARCH" -> R.string.quick_search
    "Quantity or note (optional)" -> R.string.quantity_or_note_optional
    "Quick" -> R.string.quick
    "Quick Notes" -> R.string.quick_notes
    "Quick Search" -> R.string.intro_search_title
    "Quick Search preview with a typed app name and matching result" -> R.string.intro_search_preview_cd
    "Quick apps" -> R.string.quick_apps
    "Quick note" -> R.string.quick_note
    "Quick note widget" -> R.string.quick_note_widget_page_title
    "Quick search" -> R.string.settings_quick_search
    "Quick search preview showing an app query and matching results" -> R.string.quick_search_preview_showing_an_app_query_and_matching_resul
    "Quick search shortcut" -> R.string.quick_search_shortcut
    "Quiet" -> R.string.quiet
    "Quiet Battery" -> R.string.quiet_battery
    "Quiet Blocks" -> R.string.quiet_blocks
    "Quiet Gauge" -> R.string.quiet_gauge
    "Quiet Halo" -> R.string.quiet_halo
    "Quiet Rail" -> R.string.quiet_rail
    "Quiet home" -> R.string.quiet_home
    "Quiet transitions keep attention on content." -> R.string.quiet_transitions_keep_attention_on_content
    "Quiet · Gentle · Soft · Balanced · Quick · Float · Focus · Bright · Bold · Classic" -> R.string.quiet_gentle_soft_balanced_quick_float_focus_bright_bold_cla
    "Quiet Â· Gentle Â· Soft Â· Balanced Â· Quick Â· Float Â· Focus Â· Bright Â· Bold Â· Classic" -> R.string.quiet_gentle_soft_balanced_quick_float_focus_bright_bold_cla
    "READABILITY STYLES" -> R.string.readability_styles
    "RECENT ROUNDS" -> R.string.recent_rounds
    "Radial Steps" -> R.string.radial_steps
    "Rain" -> R.string.rain
    "Rate KabirUI 6" -> R.string.feedback_rating_title
    "Rate KabirUI 6: %1\$d stars" -> R.string.feedback_star_description
    "Rate KabirUI on Play Store" -> R.string.feedback_play_store_action
    "Rate and share feedback" -> R.string.feedback_rate_action
    "React to schedules, Wi-Fi, headphones, unlocks, or battery" -> R.string.react_to_schedules_wi_fi_headphones_unlocks_or_battery
    "Read" -> R.string.read
    "Read \$title" -> R.string.read_title
    "Read a chapter" -> R.string.read_a_chapter
    "Read every day" -> R.string.read_every_day
    "Readability" -> R.string.readability
    "Ready" -> R.string.battery_status_ready
    "Ready to add" -> R.string.ready_to_add
    "Ready to enable" -> R.string.ready_to_enable
    "Recent" -> R.string.recent
    "Recent apps" -> R.string.recent_apps
    "Recent rounds" -> R.string.recent_rounds_2
    "Recently added" -> R.string.recently_added
    "Recommended" -> R.string.tier_recommended
    "Recommended for this phone: %1\$s" -> R.string.tier_recommended_for_phone
    "Red" -> R.string.red
    "Release notes" -> R.string.release_notes
    "Remember this" -> R.string.remember_this
    "Remove" -> R.string.remove
    "Remove \$app from the drawer?" -> R.string.remove_named_app_from_drawer_question
    "Remove \$name from favorites" -> R.string.remove_wallpaper_favorite
    "Remove a dock app first" -> R.string.remove_a_dock_app_first
    "Remove from dock" -> R.string.remove_from_dock
    "Remove from drawer" -> R.string.remove_from_drawer
    else -> null
}

@StringRes
private fun englishStringIdPart13(english: String): Int? = when (english) {
    "Remove from home screen" -> R.string.remove_home_shortcut
    "Remove schedule for \$targetName" -> R.string.remove_schedule_for_targetname
    "Remove widget" -> R.string.remove_widget
    "Removing…" -> R.string.removing
    "Rename" -> R.string.rename
    "Rename \$name" -> R.string.rename_named_category
    "Rename category" -> R.string.rename_category
    "Rename mode" -> R.string.rename_mode
    "Reorder or manage categories." -> R.string.reorder_or_manage_categories
    "Reorder tabs or add custom categories." -> R.string.reorder_tabs_or_add_custom_categories
    "Replay" -> R.string.replay
    "Replay intro" -> R.string.replay_intro
    "Report a bug" -> R.string.feedback_bug_action
    "Require fingerprint or screen lock to view the Hidden tab." -> R.string.require_fingerprint_or_screen_lock_to_view_the_h_46828111
    "Rescan folders" -> R.string.rescan_folders
    "Reset" -> R.string.reset
    "Reset appearance" -> R.string.reset_appearance
    "Reset the crop and brightness" -> R.string.reset_the_crop_and_brightness
    "Reset this app" -> R.string.reset_this_app
    "Reset timer" -> R.string.reset_timer
    "Reset tuning" -> R.string.reset_tuning
    "Resolution" -> R.string.resolution
    "Respect Android reduced-motion settings" -> R.string.respect_android_reduced_motion_settings
    "Restart" -> R.string.pocket_restart
    "Restore a backup" -> R.string.restore_from_backup
    "Restore backup?" -> R.string.restore_backup
    "Restore backup\\?" -> R.string.restore_backup
    "Restore from backup" -> R.string.restore_from_backup
    "Restoring your backup…" -> R.string.restoring_your_backup
    "Result types" -> R.string.result_types
    "Resume schedule" -> R.string.settings_resume_schedule
    "Retry" -> R.string.retry
    "Reusable text, ready when you need it." -> R.string.reusable_text_ready_when_you_need_it
    "Reuters" -> R.string.reuters
    "Review setup" -> R.string.review_setup
    "Right" -> R.string.right
    "Rings" -> R.string.rings
    "Roomier touch targets and large app icons." -> R.string.roomier_touch_targets_and_large_app_icons
    "Rose" -> R.string.rose
    "Rose Ink" -> R.string.rose_ink
    "Round" -> R.string.round
    "Round icons, comfortable labels, and badges." -> R.string.round_icons_comfortable_labels_and_badges
    "Rounded" -> R.string.rounded
    "Rounded Kabir look" -> R.string.rounded_kabir_look
    "Row of dock and recent apps" -> R.string.row_of_dock_and_recent_apps
    "Rows" -> R.string.rows
    "Run a focus timer with custom lengths" -> R.string.run_a_focus_timer_with_custom_lengths
    "Run home setup" -> R.string.run_home_setup
    "S" -> R.string.s
    "SAVED HOME STYLES" -> R.string.saved_home_styles
    "SE" -> R.string.se
    "SEARCH PROFILES" -> R.string.search_profiles
    "SEC" -> R.string.clock_face_second
    "SM-L705F" -> R.string.sm_l705f
    "SW" -> R.string.sw
    "Sans serif" -> R.string.sans_serif
    "Satin Horizon" -> R.string.satin_horizon
    "Save" -> R.string.save
    "Save \$name to favorites" -> R.string.save_wallpaper_favorite
    "Save \$title widget" -> R.string.save_title_widget
    "Save a backup" -> R.string.create_backup
    "Save a link" -> R.string.save_a_link
    "Save a named set of installed apps for a project, class, or routine, then open the apps in your preferred order." -> R.string.save_a_named_set_of_installed_apps_for_a_project_e2a85e67
    "Save a setup after fine-tuning it, then switch back to it whenever you like." -> R.string.save_a_setup_after_fine_tuning_it_then_switch_back_to_it_whe
    "Save a style before exporting." -> R.string.save_a_style_before_exporting
    "Save a website, map, or page you often revisit." -> R.string.save_a_website_map_or_page_you_often_revisit
    "Save a whole look and switch back later" -> R.string.settings_style_studios_sub
    "Save a widget from Built-in or Apps and it will appear here." -> R.string.widget_favorites_empty_message
    "Save and transfer icon styles" -> R.string.save_and_transfer_icon_styles
    "Save app groups for a project or routine" -> R.string.save_app_groups_for_a_project_or_routine
    "Save current" -> R.string.save_current
    "Save different home screens for work, study, or downtime. Switch manually or set a schedule." -> R.string.save_different_home_screens_for_work_study_or_do_c2f51c97
    "Save events and see how many days remain. Add the existing KabirUI countdown widget to your home screen when you want the date in view." -> R.string.save_events_and_see_how_many_days_remain_add_the_bfc13d6b
    "Save high-contrast profiles" -> R.string.save_high_contrast_profiles
    "Save links with your own labels" -> R.string.save_links_with_your_own_labels
    "Save links worth keeping" -> R.string.save_links_worth_keeping
    "Save notes locally" -> R.string.save_notes_locally
    "Save picks" -> R.string.save_picks
    "Save profiles for different routines" -> R.string.save_profiles_for_different_routines
    "Save reusable text, then copy it in one tap." -> R.string.save_reusable_text_then_copy_it_in_one_tap
    "Save schedule" -> R.string.save_schedule
    "Save separate layouts, docks, and wallpapers for work, study, or downtime. Switch manually or set a weekly schedule." -> R.string.save_separate_layouts_docks_and_wallpapers_for_w_428522a5
    "Save the apps you reach for together." -> R.string.save_the_apps_you_reach_for_together
    "Save this style" -> R.string.save_this_style
    "Save wallpaper" -> R.string.save_wallpaper
    "Save your Home Modes, schedules, wallpapers, custom icons, drawer categories, and settings to a backup file." -> R.string.save_your_home_modes_schedules_wallpapers_custom_icons_drawe
    "Save, copy and transfer styles" -> R.string.save_copy_and_transfer_styles
    "Saved \$count" -> R.string.widget_saved_count
    "Saved KabirUI widgets" -> R.string.saved_kabirui_widgets
    "Saved app widgets" -> R.string.saved_app_widgets
    "Saved links" -> R.string.saved_links
    "Saved looks" -> R.string.settings_saved_looks
    "Saved mode" -> R.string.saved_mode
    "Saved only on this phone. You can replace a style by saving with the same name." -> R.string.saved_only_on_this_phone_you_can_replace_a_style_94c46de8
    "Saved styles" -> R.string.saved_styles
    "Saved to this Home Mode" -> R.string.saved_to_this_home_mode
    "Say your quick note" -> R.string.productivity_widget_speech_prompt
    "Schedules" -> R.string.schedules
    "Science" -> R.string.news_topic_science
    "Science briefs you can skim" -> R.string.science_briefs_you_can_skim
    else -> null
}

@StringRes
private fun englishStringIdPart14(english: String): Int? = when (english) {
    "Science briefs you can skim in a minute" -> R.string.science_briefs_you_can_skim_in_a_minute
    "Score \$score/1000 caps motion, glass, and blur. Android’s reduced-motion setting and Quiet preset still take priority." -> R.string.motion_score_description
    "Score %1\$d · %2\$s · %3\$s" -> R.string.tier_score_live_summary
    "Search" -> R.string.search
    "Search \$name" -> R.string.pocket_search_named
    "Search Google" -> R.string.search_google
    "Search Play Store" -> R.string.search_play_store
    "Search Wi-Fi, Bluetooth, display, and system settings" -> R.string.search_wi_fi_bluetooth_display_and_system_settings
    "Search and panels glide a short distance." -> R.string.search_and_panels_glide_a_short_distance
    "Search and pin important ideas" -> R.string.search_and_pin_important_ideas
    "Search apps" -> R.string.search_apps
    "Search apps (e.g. Spotify)" -> R.string.search_apps_e_g_spotify
    "Search apps and more" -> R.string.search_apps_and_more
    "Search apps and widgets" -> R.string.search_apps_and_widgets
    "Search appsâ¦" -> R.string.search_apps_2
    "Search apps…" -> R.string.search_apps_2
    "Search background" -> R.string.search_background
    "Search bar" -> R.string.search_bar
    "Search cities" -> R.string.search_cities
    "Search everything" -> R.string.search_everything
    "Search features and tools" -> R.string.search_features_and_tools
    "Search first" -> R.string.search_first
    "Search for an app to add its widgets, or skip for now." -> R.string.search_for_an_app_to_add_its_widgets_or_skip_for_now
    "Search installed and KabirUI apps" -> R.string.search_installed_and_kabirui_apps
    "Search languages" -> R.string.language_search_placeholder
    "Search on-device apps and settings without online suggestions." -> R.string.search_on_device_apps_and_settings_without_onlin_79fdb064
    "Search results change with little visual travel." -> R.string.search_results_change_with_little_visual_travel
    "Search selected local folders" -> R.string.search_selected_local_folders
    "Search settings" -> R.string.settings_search_placeholder
    "Search style" -> R.string.search_style
    "Search styles" -> R.string.search_styles
    "Search wallpapers" -> R.string.search_wallpapers
    "Search web: \$suggestion" -> R.string.search_web_suggestion
    "Search widgets" -> R.string.search_widgets
    "Searching…" -> R.string.searching
    "Seconds Grid" -> R.string.seconds_grid
    "Security" -> R.string.security
    "See days remaining at a glance" -> R.string.see_days_remaining_at_a_glance
    "See larger" -> R.string.see_larger
    "See what changed · tap to read" -> R.string.see_what_changed_tap_to_read
    "See your current streak for each habit" -> R.string.see_your_current_streak_for_each_habit
    "Segments" -> R.string.segments
    "Select KabirUI in your phone's default home app settings." -> R.string.select_kabirui_in_your_phones_default_home_app_settings
    "Select apps" -> R.string.select_apps
    "Select the apps you want on your home screen." -> R.string.select_the_apps_you_want_on_your_home_screen
    "Selected" -> R.string.selected
    "Selected apps (\$count)" -> R.string.setup_selected_apps_count
    "Selected apps hidden." -> R.string.selected_apps_hidden
    "Send feedback" -> R.string.feedback_submit_button
    "Sending…" -> R.string.feedback_sending
    "Separate layouts for different times" -> R.string.separate_layouts_for_different_times
    "Separate layouts, docks and wallpapers" -> R.string.separate_layouts_docks_and_wallpapers
    "Serif" -> R.string.serif
    "Session length" -> R.string.session_length
    "Set KabirUI as default" -> R.string.set_kabirui_as_default
    "Set a focus length, name the session, and keep a lightweight record of completed rounds." -> R.string.set_a_focus_length_name_the_session_and_keep_a_l_492fe866
    "Set app-first or web-first results" -> R.string.set_app_first_or_web_first_results
    "Set default launcher" -> R.string.set_default_launcher
    "Set icon shape and size, labels, icon packs, and badges, then save or export icon profiles." -> R.string.set_icon_shape_and_size_labels_icon_packs_and_ba_2c484945
    "Set the city for your weather forecast." -> R.string.set_the_city_for_your_weather_forecast
    "Set timer name and duration." -> R.string.set_timer_name_and_duration
    "Set up" -> R.string.set_up
    "Set up a fingerprint or screen lock in Android settings first." -> R.string.set_up_a_fingerprint_or_screen_lock_in_android_settings_firs
    "Set up a home mode" -> R.string.set_up_a_home_mode
    "Set up a home screen for work, school, or weekends" -> R.string.settings_home_modes_sub
    "Set up home screen" -> R.string.set_up_home_screen
    "Set up music access" -> R.string.set_up_music_access
    "Set up widget" -> R.string.import_setup_widget
    "Set up your apps, layout, and wallpaper now, or start with a blank home screen." -> R.string.setup_choice_copy
    "Set wallpaper" -> R.string.set_wallpaper
    "Settings" -> R.string.settings
    "Shape your home screen" -> R.string.shape_your_home_screen
    "Shape, scale, labels, and badges" -> R.string.settings_preset_icons_sub
    "Shape, size, labels, and notification badges" -> R.string.settings_icons_sub
    "Share a rating or report a bug to help improve KabirUI 6." -> R.string.feedback_section_copy
    "Shopping List" -> R.string.shopping_list
    "Shopping list" -> R.string.shopping_list_2
    "Short" -> R.string.str_short
    "Short, responsive transitions." -> R.string.short_responsive_transitions
    "Show AM / PM" -> R.string.show_am_pm
    "Show Google search suggestions as you type" -> R.string.show_google_search_suggestions_as_you_type
    "Show Now on home" -> R.string.show_now_on_home
    "Show Wallpaper, Widgets, Apps text under each icon. Off keeps icons only." -> R.string.settings_edit_tray_labels_sub
    "Show a shortcut to search Google Play" -> R.string.show_a_shortcut_to_search_google_play
    "Show album art in the background." -> R.string.show_album_art_in_the_background
    "Show album artwork" -> R.string.show_album_artwork
    "Show app label" -> R.string.show_app_label
    "Show app labels" -> R.string.show_app_labels
    "Show battery percentage" -> R.string.show_battery_percentage
    "Show battery percentage." -> R.string.show_battery_percentage_2
    "Show battery widget" -> R.string.show_battery_widget
    "Show charge status" -> R.string.show_charge_status
    "Show charging and low battery labels." -> R.string.show_charging_and_low_battery_labels
    "Show charging icon" -> R.string.show_charging_icon
    "Show city name" -> R.string.show_city_name
    "Show clock widget" -> R.string.show_clock_widget
    "Show completed items" -> R.string.show_completed_items
    "Show date" -> R.string.show_date
    "Show details" -> R.string.show_details
    "Show hourly forecast" -> R.string.show_hourly_forecast
    else -> null
}

@StringRes
private fun englishStringIdPart15(english: String): Int? = when (english) {
    "Show humidity, wind, and rain chance." -> R.string.show_humidity_wind_and_rain_chance
    "Show notification badges" -> R.string.show_notification_badges
    "Show percentage" -> R.string.show_percentage
    "Show playback progress" -> R.string.show_playback_progress
    "Show seconds" -> R.string.show_seconds
    "Show suggested apps based on recent usage" -> R.string.show_suggested_apps_based_on_recent_usage
    "Show the charging bolt icon." -> R.string.show_the_charging_bolt_icon
    "Show track progress bar." -> R.string.show_track_progress_bar
    "Show upcoming hours on larger widgets." -> R.string.show_upcoming_hours_on_larger_widgets
    "Show weather" -> R.string.show_weather
    "Show weather condition" -> R.string.show_weather_condition
    "Show weather details" -> R.string.show_weather_details
    "Show your most used apps from the past week. Data stays on your device." -> R.string.show_your_most_used_apps_from_the_past_week_data_1e4a0fb4
    "Shown on your home screen and in the app drawer" -> R.string.shown_on_your_home_screen_and_in_the_app_drawer
    "Shows whichever app is currently playing." -> R.string.shows_whichever_app_is_currently_playing
    "Sidecar" -> R.string.sidecar
    "Signal Rail" -> R.string.signal_rail
    "Signal Split" -> R.string.signal_split
    "Skip intro" -> R.string.skip_intro
    "Skip spot" -> R.string.skip_spot
    "Slower timing with a small, soft shift." -> R.string.slower_timing_with_a_small_soft_shift
    "Small first step (optional)" -> R.string.small_first_step_optional
    "Small routines, one day at a time" -> R.string.small_routines_one_day_at_a_time
    "Small thoughts, kept close." -> R.string.small_thoughts_kept_close
    "Smaller icons, no labels, and quiet badge dots." -> R.string.smaller_icons_no_labels_and_quiet_badge_dots
    "Smart search" -> R.string.smart_search
    "Snow" -> R.string.snow
    "Social together" -> R.string.social_together
    "Soft" -> R.string.soft
    "Soft Cell" -> R.string.soft_cell
    "Soft Gradient" -> R.string.soft_gradient
    "Soft Grid" -> R.string.soft_grid
    "Soft Meridian" -> R.string.soft_meridian
    "Soft blue hour" -> R.string.soft_blue_hour
    "Soft circle" -> R.string.soft_circle
    "Soft squircle" -> R.string.soft_squircle
    "Solar Arc" -> R.string.solar_arc
    "Some folders could not be read. Reconnect access in Settings." -> R.string.some_folders_could_not_be_read_reconnect_access_becc2075
    "Sort A to Z" -> R.string.sort_a_to_z
    "Sort apps" -> R.string.sort_apps
    "Sort recently added first" -> R.string.sort_recently_added_first
    "Sound" -> R.string.sound
    "Sources, frosted panel, web-first order" -> R.string.settings_preset_search_sub
    "Sourdough" -> R.string.sourdough
    "Spectral Sweep" -> R.string.spectral_sweep
    "Split Gauge" -> R.string.split_gauge
    "Split Stack" -> R.string.split_stack
    "Spreads apps across the screen by category." -> R.string.spreads_apps_across_the_screen_by_category
    "Square" -> R.string.square
    "Squircle" -> R.string.squircle
    "Stacked Current" -> R.string.stacked_current
    "Standard controls" -> R.string.studio_standard_controls
    "Standard text and spacing with the current contrast." -> R.string.standard_text_and_spacing_with_the_current_contrast
    "Start a session and keep your completed rounds" -> R.string.start_a_session_and_keep_your_completed_rounds
    "Start arranging" -> R.string.start_arranging
    "Start blank" -> R.string.setup_start_blank
    "Start focus" -> R.string.start_focus
    "Start from a layout preset" -> R.string.start_from_a_layout_preset
    "Start guided setup" -> R.string.setup_start_guided
    "Start listening" -> R.string.start_listening
    "Start setup" -> R.string.start_setup
    "Start with Featured · browse All if you want every face" -> R.string.start_with_featured_browse_all_if_you_want_every_face
    "Start with Featured Â· browse All if you want every face" -> R.string.start_with_featured_browse_all_if_you_want_every_face
    "Start with ten minutes" -> R.string.start_with_ten_minutes
    "Status Bar" -> R.string.status_bar
    "Status Line" -> R.string.status_line
    "Status unavailable" -> R.string.battery_status_unknown
    "Stay with one thing." -> R.string.stay_with_one_thing
    "Stays on your phone" -> R.string.stays_on_your_phone
    "Step Ladder" -> R.string.step_ladder
    "Steps to reproduce (optional)" -> R.string.feedback_bug_steps_label
    "Storage" -> R.string.storage
    "Stories open in your browser. Content comes from Google News RSS." -> R.string.stories_open_in_your_browser_content_comes_from_google_news
    "Stronger borders and more distinct controls." -> R.string.stronger_borders_and_more_distinct_controls
    "Stronger borders and text contrast" -> R.string.stronger_borders_and_text_contrast
    "Studios keep presets and transfer. Everyday controls live under Home and Use." -> R.string.studios_keep_presets_and_transfer_everyday_controls_live_und
    "Study" -> R.string.study
    "Study desk" -> R.string.study_desk
    "Style" -> R.string.style
    "Style default / white" -> R.string.style_default_white
    "Style name" -> R.string.style_name
    "Style pack exported" -> R.string.style_pack_exported
    "Style saved" -> R.string.style_saved
    "Suggested" -> R.string.suggested
    "Suggested apps appear here as you use KabirUI." -> R.string.suggested_apps_appear_here_as_you_use_kabirui
    "Suggested apps for this moment." -> R.string.suggested_apps_for_this_moment
    "Suggestions based on your routine" -> R.string.suggestions_based_on_your_routine
    "Sun Dial" -> R.string.sun_dial
    "Sunline" -> R.string.sunline
    "Sunlit Rail" -> R.string.sunlit_rail
    "Sunrise Arc" -> R.string.sunrise_arc
    "Sunset Arc" -> R.string.sunset_arc
    "Supports ADW and Nova icon packs. Unmatched apps keep their default icon." -> R.string.supports_adw_and_nova_icon_packs_unmatched_apps_keep_their_d
    "Swipe down from home and type an app name." -> R.string.intro_search_copy
    "Swipe down on home" -> R.string.swipe_down_on_home
    "Swipe down on the home screen to search" -> R.string.swipe_down_on_the_home_screen_to_search
    "Swipe right from home for Google News headlines. Pick a topic and open stories in your browser." -> R.string.swipe_right_from_home_for_google_news_headlines_fbe13ffb
    "Swipe up from home to see your apps." -> R.string.intro_drawer_copy
    "Swipe up on home" -> R.string.swipe_up_on_home
    "Switch" -> R.string.s_switch
    else -> null
}

@StringRes
private fun englishStringIdPart16(english: String): Int? = when (english) {
    "Switch between grid and list" -> R.string.switch_between_grid_and_list
    "Switch by hand or on a schedule" -> R.string.switch_by_hand_or_on_a_schedule
    "Switch to" -> R.string.switch_to
    "System" -> R.string.settings_section_system
    "System animations are off. Your score is saved." -> R.string.tier_system_motion_off
    "System default" -> R.string.language_system_default
    "System default, English variants, plus beta translations: Afrikaans, Amharic, Arabic, Azerbaijani, Bangla, and Filipino. Non-English packs may still show some English strings while the custom languages system is developed." -> R.string.system_default_english_variants_plus_beta_transl_b90238d6
    "System icons" -> R.string.system_icons
    "System settings" -> R.string.system_settings
    "System-style drawer and search" -> R.string.system_style_drawer_and_search
    "T" -> R.string.t
    "Take it" -> R.string.take_it
    "Tall Stack" -> R.string.tall_stack
    "Tap Edit to add \$content." -> R.string.pocket_item_empty_prompt
    "Tap Edit to add a note." -> R.string.productivity_widget_add_note
    "Tap Edit to write a note." -> R.string.productivity_widget_write_note
    "Tap a story to read in your browser" -> R.string.tap_a_story_to_read_in_your_browser
    "Tap an app to place it here" -> R.string.tap_an_app_to_place_it_here
    "Tap an app to remove it." -> R.string.tap_an_app_to_remove_it
    "Tap any look to apply it right away." -> R.string.tap_any_look_to_apply_it_right_away
    "Tap to copy your saved text" -> R.string.tap_to_copy_your_saved_text
    "Tap to open \$appName" -> R.string.tap_to_open_appname
    "Target date" -> R.string.target_date
    "Teardrop" -> R.string.teardrop
    "Technology" -> R.string.news_topic_technology
    "Temperature" -> R.string.temperature
    "Ten Segments" -> R.string.ten_segments
    "Ten ways to make the launcher feel like yours." -> R.string.ten_ways_to_make_the_launcher_feel_like_yours
    "Terms of Use" -> R.string.terms_of_use
    "Terracotta" -> R.string.terracotta
    "Text Snippets" -> R.string.text_snippets
    "Text across pages, app labels, and widgets" -> R.string.settings_universal_font_sub
    "Text color" -> R.string.text_color
    "Text or voice note on your home screen" -> R.string.text_or_voice_note_on_your_home_screen
    "Text size, contrast, touch targets" -> R.string.settings_preset_accessibility_sub
    "Text snippets" -> R.string.text_snippets_2
    "Text to copy" -> R.string.text_to_copy
    "Thank you" -> R.string.thank_you
    "Thanks for helping improve KabirUI" -> R.string.feedback_success_title
    "Thanks for your help. I appreciate it." -> R.string.thanks_for_your_help_i_appreciate_it
    "That app isnât available right now." -> R.string.that_app_isn_t_available_right_now
    "That app isn’t available right now." -> R.string.that_app_isn_t_available_right_now
    "That category could not be created." -> R.string.that_category_could_not_be_created
    "That category name is already in use." -> R.string.that_category_name_is_already_in_use
    "That saved style is no longer available." -> R.string.that_saved_style_is_no_longer_available
    "That spot is already in use." -> R.string.that_spot_is_already_in_use
    "The active home mode could not be opened." -> R.string.the_active_home_mode_could_not_be_opened
    "The category is no longer available." -> R.string.the_category_is_no_longer_available
    "The drawer and overlays open with a noticeable shift." -> R.string.the_drawer_and_overlays_open_with_a_noticeable_shift
    "The drawer settles in without a sharp entrance." -> R.string.the_drawer_settles_in_without_a_sharp_entrance
    "The largest supported text and touch controls." -> R.string.the_largest_supported_text_and_touch_controls
    "The preview updates with your selected font. Change it anytime in Universal Font settings." -> R.string.the_preview_updates_with_your_selected_font_change_it_anytim
    "The previous style could not be restored" -> R.string.the_previous_style_could_not_be_restored
    "The saved widget space is no longer available." -> R.string.import_widget_slot_unavailable
    "The selected file could not be opened." -> R.string.the_selected_file_could_not_be_opened
    "The style pack contains an invalid profile." -> R.string.the_style_pack_contains_an_invalid_profile
    "The style pack has an invalid number of profiles." -> R.string.the_style_pack_has_an_invalid_number_of_profiles
    "The style pack has no profiles." -> R.string.the_style_pack_has_no_profiles
    "The terms for using KabirUI and its features." -> R.string.the_terms_for_using_kabirui_and_its_features
    "The things you want to bring home." -> R.string.the_things_you_want_to_bring_home
    "Theme" -> R.string.theme
    "Then return" -> R.string.then_return
    "There isnât enough room to restore the grid yet." -> R.string.there_isn_t_enough_room_to_restore_the_grid_yet
    "There isn’t enough room for that home grid yet" -> R.string.there_isn_t_enough_room_for_that_home_grid_yet
    "There isn’t enough room to restore the grid yet." -> R.string.there_isn_t_enough_room_to_restore_the_grid_yet
    "Thereâs no room for that. Move or remove something first." -> R.string.there_s_no_room_for_that_move_or_remove_something_first
    "There’s no room for that. Move or remove something first." -> R.string.there_s_no_room_for_that_move_or_remove_something_first
    "Thermal Scale" -> R.string.thermal_scale
    "These stars are private feedback for KabirUI. They will not post a Play Store review." -> R.string.feedback_rating_private_note
    "This KabirUI tool and its saved settings." -> R.string.this_kabirui_tool_and_its_saved_settings
    "This deletes the mode, its layout, and its wallpaper." -> R.string.this_deletes_the_mode_its_layout_and_its_wallpaper
    "This feature is enabled and available from KabirUI apps in the drawer." -> R.string.this_feature_is_enabled_and_available_from_kabir_2cebf06c
    "This folder is empty. Edit it to add apps." -> R.string.this_folder_is_empty_edit_it_to_add_apps
    "This is a KabirUI mix of your selected RSS topics on this device, not a Google account-ranked feed." -> R.string.news_for_you_local_feed_note
    "This mode has its own pages, dock, and wallpaper. The app drawer stays shared." -> R.string.this_mode_has_its_own_pages_dock_and_wallpaper_t_45242dda
    "This removes the drawer shortcut only. Its settings stay on this phone." -> R.string.drawer_shortcut_removal_details
    "This removes the drawer shortcut only. Your settings stay on this phone." -> R.string.this_removes_the_drawer_shortcut_only_your_setti_a619ba62
    "This replaces your current Home Modes, schedules, and settings with the backup file. You'll need to re-add Android widgets and permissions." -> R.string.this_replaces_your_current_home_modes_schedules_and_settings
    "This setup could not be saved." -> R.string.this_setup_could_not_be_saved
    "This style category is unavailable." -> R.string.this_style_category_is_unavailable
    "This style could not be applied" -> R.string.this_style_could_not_be_applied
    "This style pack belongs to another studio." -> R.string.this_style_pack_belongs_to_another_studio
    "This style pack is empty or too large." -> R.string.this_style_pack_is_empty_or_too_large
    "This style pack is too large." -> R.string.this_style_pack_is_too_large
    "This version’s changes" -> R.string.settings_whats_new_sub
    "This widget is no longer available." -> R.string.this_widget_is_no_longer_available
    "This widget is too large for the saved space." -> R.string.import_widget_too_large
    "This will replace your current home screen layout." -> R.string.this_will_replace_your_current_home_screen_layout
    "Thunderstorms" -> R.string.thunderstorms
    "Tide Fill" -> R.string.tide_fill
    "Time format" -> R.string.time_format
    "Time format, city, and what the clock shows" -> R.string.settings_clock_weather_sub
    "Time format, weather, color, and layout" -> R.string.time_format_weather_color_and_layout
    "Time size" -> R.string.time_size
    "Time, date, and local weather" -> R.string.time_date_and_local_weather
    "Time: \$time" -> R.string.home_mode_schedule_time
    "Timer name" -> R.string.timer_name
    "Timer widget" -> R.string.timer_widget
    "Tip: type 'wifi', 'call Alex', or 'web ramen' for quick actions." -> R.string.tip_type_wifi_call_alex_or_web_ramen_for_quick_actions
    "Today" -> R.string.today
    else -> null
}

@StringRes
private fun englishStringIdPart17(english: String): Int? = when (english) {
    "Tool" -> R.string.tool
    "Tools" -> R.string.tools
    "Top left" -> R.string.top_left
    "Top right" -> R.string.top_right
    "Topic chips for Tech, World, and more" -> R.string.topic_chips_for_tech_world_and_more
    "Track dates that matter to you" -> R.string.track_dates_that_matter_to_you
    "Transition length" -> R.string.transition_length
    "Translucent drawer over wallpaper, slimmer Quick Search, and rounded recent chips." -> R.string.translucent_drawer_over_wallpaper
    "Transparent background." -> R.string.transparent_background_description
    "Try a different name or clear the search." -> R.string.settings_no_results_hint
    "Try again" -> R.string.try_again
    "Tue, 06 Nov 2026 07:00:00 GMT" -> R.string.tue_06_nov_2026_07_00_00_gmt
    "Tue, 06 Nov 2026 07:30:00 GMT" -> R.string.tue_06_nov_2026_07_30_00_gmt
    "Tue, 06 Nov 2026 08:00:00 GMT" -> R.string.tue_06_nov_2026_08_00_00_gmt
    "Tune duration and movement" -> R.string.tune_duration_and_movement
    "Tune icon shape and scale" -> R.string.tune_icon_shape_and_scale
    "Tune your app library" -> R.string.tune_your_app_library
    "Turn off" -> R.string.turn_off
    "Turn off \$app?" -> R.string.turn_off_named_feature_question
    "Turn off %1\$s?" -> R.string.settings_feature_turn_off
    "Turn off Free placement to adjust grid columns and rows." -> R.string.turn_off_free_placement_to_adjust_grid_columns_and_rows
    "Turn off double-tap and swipe down; swipe up still opens apps." -> R.string.turn_off_double_tap_and_swipe_down_swipe_up_stil_e3a49e8e
    "Turn off feature" -> R.string.turn_off_feature
    "Turn on Adaptive Home in Settings to show a small row of suggested apps based on the time of day. Off by default." -> R.string.turn_on_adaptive_home_in_settings_to_show_a_small_row_of_sug
    "Turn on Usage Access to rank apps from the last seven days." -> R.string.turn_on_usage_access_to_rank_apps_from_the_last_seven_days
    "Turn optional launcher features on or off" -> R.string.settings_features_sub
    "Turning off this feature also clears: \$data" -> R.string.turning_off_feature_clears_data
    "Turns this on inside KabirUI. Nothing is downloaded separately." -> R.string.turns_this_on_inside_kabirui_nothing_is_download_d1d07451
    "Twenty Ticks" -> R.string.twenty_ticks
    "Type Study" -> R.string.type_study
    "Type or dictate a note." -> R.string.quick_note_widget_page_subtitle
    "UP NEXT" -> R.string.up_next
    "UTF-8" -> R.string.utf_8
    "Unavailable mode" -> R.string.unavailable_mode
    "Undo last style change" -> R.string.undo_last_style_change
    "Undo or transfer a setup" -> R.string.undo_or_transfer_a_setup
    "Unhide app" -> R.string.unhide_app
    "Unhurried timing with light movement." -> R.string.unhurried_timing_with_light_movement
    "Universal Font" -> R.string.universal_font
    "Universal font" -> R.string.settings_universal_font
    "Unknown KabirUI feature" -> R.string.unknown_kabirui_feature
    "Unlock hidden apps" -> R.string.unlock_hidden_apps
    "Unlock to view hidden apps in KabirUI." -> R.string.unlock_to_view_hidden_apps_in_kabirui
    "Unlock to view." -> R.string.unlock_to_view
    "Unlock your home screen to make changes." -> R.string.unlock_your_home_screen_to_make_changes
    "Unsave \$title widget" -> R.string.unsave_title_widget
    "Unsupported KabirUI feature catalog" -> R.string.unsupported_kabirui_feature_catalog
    "Unsupported style pack." -> R.string.unsupported_style_pack
    "Up to \$count items" -> R.string.pocket_up_to_item_count
    "Up to 10,000 files indexed per folder." -> R.string.up_to_10_000_files_indexed_per_folder
    "Update" -> R.string.update
    "Update available: v" -> R.string.update_available_version
    "Updates and more from Kabir Invents." -> R.string.updates_and_more_from_kabir_invents
    "Updates every second." -> R.string.updates_every_second
    "Usage Access" -> R.string.usage_access
    "Usage Access is active." -> R.string.usage_access_is_active
    "Usage Access is optional. Without it, suggestions are based on apps you open from KabirUI. You can turn this off or clear history in Settings." -> R.string.usage_access_is_optional_without_it_suggestions_are_based_on
    "Use" -> R.string.use
    "Use %1\$s" -> R.string.tier_use_selected
    "Use Usage Access" -> R.string.use_usage_access
    "Use a 4 × 6 grid and lock accidental home edits." -> R.string.use_a_4_6_grid_and_lock_accidental_home_edits
    "Use a future date like 2026-12-31." -> R.string.use_a_future_date_like_2026_12_31
    "Use a home-screen swipe for Search and keep the drawer on swipe up." -> R.string.use_a_home_screen_swipe_for_search_and_keep_the_f6f856cd
    "Use a photo from your phone" -> R.string.use_a_photo_from_your_phone
    "Use guided setup" -> R.string.use_guided_setup
    "Use it across KabirUI and its widgets" -> R.string.use_it_across_kabirui_and_its_widgets
    "Use one font across KabirUI screens, built-in widgets, and app labels." -> R.string.use_one_font_across_kabirui_screens_built_in_wid_753f33ff
    "Use recommended (%1\$d)" -> R.string.tier_use_recommended_score
    "Use the default name" -> R.string.use_the_default_name
    "Use this accent color." -> R.string.use_this_accent_color
    "Use this layout" -> R.string.use_this_layout
    "Use timed switches and pause windows" -> R.string.use_timed_switches_and_pause_windows
    "Use when playing" -> R.string.use_when_playing
    "Useful apps, right now" -> R.string.useful_apps_right_now
    "User-Agent" -> R.string.user_agent
    "Usually opened around this time" -> R.string.usually_opened_around_this_time
    "Vertical Cell" -> R.string.vertical_cell
    "View release notes" -> R.string.view_release_notes
    "View selected" -> R.string.view_selected
    "View the welcome walkthrough again" -> R.string.view_the_welcome_walkthrough_again
    "Violet" -> R.string.violet
    "Visible items" -> R.string.visible_items
    "Visit the bookshop\nTry a new coffee place" -> R.string.visit_the_bookshop_try_a_new_coffee_place
    "Visual effects" -> R.string.settings_performance
    "Voice input is unavailable here. You can still type your note." -> R.string.voice_input_is_unavailable_here_you_can_still_type_your_note
    "Voice input is unavailable." -> R.string.voice_input_is_unavailable
    "Voice input uses Android speech recognition when you tap Dictate." -> R.string.voice_input_uses_android_speech_recognition_when_you_tap_dic
    "Voltage Grid" -> R.string.voltage_grid
    "W" -> R.string.w
    "WHATâS NEW" -> R.string.what_s_new
    "Wallpaper" -> R.string.wallpaper
    "Wallpaper & style" -> R.string.settings_section_wallpaper_style
    "Wallpaper Market" -> R.string.settings_wallpaper_market
    "Wallpaper Market is always available from KabirUI apps in the drawer, or open it here." -> R.string.wallpaper_market_is_always_available_from_kabiru_4623e707
    "Wallpaper Studio" -> R.string.wallpaper_studio
    "Wallpaper colors" -> R.string.wallpaper_colors
    "Wallpaper dimming" -> R.string.wallpaper_dimming
    "Wallpaper is set, but its settings couldn’t be saved. Open the market and try again." -> R.string.wallpaper_is_set_but_its_settings_couldn_t_be_sa_cc5dc79c
    "Wallpaper preview. Drag to reposition." -> R.string.wallpaper_preview_drag_to_reposition
    "Wallpaper saved." -> R.string.wallpaper_saved
    else -> null
}

@StringRes
private fun englishStringIdPart18(english: String): Int? = when (english) {
    "Wallpaper zoom" -> R.string.wallpaper_zoom
    "Wallpaper: \$name" -> R.string.setup_wallpaper_name
    "WallpaperMarket" -> R.string.wallpapermarket
    "Wallpapers" -> R.string.settings_wallpapers
    "Warm" -> R.string.warm
    "Warm Editorial" -> R.string.warm_editorial
    "Watch Ultra" -> R.string.watch_ultra
    "Wave Meter" -> R.string.wave_meter
    "We couldn't load your apps." -> R.string.we_couldnt_load_your_apps
    "Weather" -> R.string.weather
    "Weather city" -> R.string.weather_city
    "Weather data and city search: Open-Meteo" -> R.string.weather_data_and_city_search_open_meteo
    "Weather in \$city, \$temperature" -> R.string.weather_widget_short_description
    "Weather in \$city, \$temperature, \$condition" -> R.string.weather_widget_description
    "Weather unavailable" -> R.string.weather_unavailable
    "Weather widget" -> R.string.weather_widget
    "Web action placement" -> R.string.web_action_placement
    "Web address" -> R.string.web_address
    "Web suggestions" -> R.string.web_suggestions
    "Website" -> R.string.website
    "Website, Instagram, and optional Ko-fi" -> R.string.settings_about_sub
    "Week Dial" -> R.string.week_dial
    "Weekdays · 7:30 AM" -> R.string.weekdays_7_30_am
    "Weekend away" -> R.string.weekend_away
    "Welcome" -> R.string.welcome
    "Welcome to %1\$s" -> R.string.welcome_title
    "What double-tap and swipes open" -> R.string.settings_gestures_sub
    "What happened?" -> R.string.feedback_bug_description_label
    "What search finds and how the panel looks" -> R.string.settings_quick_search_sub
    "What to search" -> R.string.result_types
    "What you can do" -> R.string.what_you_can_do
    "Whatâs new" -> R.string.what_s_new_2
    "What’s new" -> R.string.settings_whats_new
    "When unlocked" -> R.string.when_unlocked
    "White" -> R.string.white
    "Wi-Fi" -> R.string.wi_fi
    "Wide" -> R.string.wide
    "Wide Copper" -> R.string.wide_copper
    "Wide Split" -> R.string.wide_split
    "Widget added." -> R.string.widget_added
    "Widget appearance" -> R.string.widget_appearance
    "Widget options" -> R.string.widget_options
    "Widget size" -> R.string.widget_size
    "Widget title" -> R.string.widget_title
    "Widget unavailable" -> R.string.app_widget_unavailable
    "Widgets" -> R.string.widgets
    "Widgets: \$count" -> R.string.widget_count_label
    "Wind" -> R.string.wind
    "Work" -> R.string.work
    "Work · 2 hours" -> R.string.work_2_hours
    "Working…" -> R.string.working
    "World" -> R.string.news_topic_world
    "Write a noteâ¦" -> R.string.write_a_note
    "Write a note…" -> R.string.write_a_note
    "Write it down now; search and pin it later." -> R.string.write_it_down_now_search_and_pin_it_later
    "Write or dictate a note" -> R.string.write_or_dictate_a_note
    "Write your note" -> R.string.write_your_note
    "Yesterday" -> R.string.yesterday
    "You can check this habit off once each day." -> R.string.you_can_check_this_habit_off_once_each_day
    "You can create up to \$MAX_CUSTOM_CATEGORIES custom categories." -> R.string.you_can_create_up_to_max_custom_categories_custo_fe373cad
    "You can customize or hide this KabirUI shortcut." -> R.string.kabirui_shortcut_details
    "You can open these documents again from the launcher website." -> R.string.you_can_open_these_documents_again_from_the_launcher_website
    "You can save up to \$MAX_PROFILES_PER_APP profiles here." -> R.string.you_can_save_up_to_max_profiles_per_app_profiles_here
    "Your active launcher settings and saved profiles stay on this phone." -> R.string.your_active_launcher_settings_and_saved_profiles_fbe7473d
    "Your apps" -> R.string.intro_drawer_label
    "Your default Google News topic preference." -> R.string.your_default_google_news_topic_preference
    "Your device" -> R.string.your_device
    "Your dock and recent apps" -> R.string.your_dock_and_recent_apps
    "Your feed is unavailable" -> R.string.your_feed_is_unavailable
    "Your feedback was sent." -> R.string.feedback_success_message
    "Your home" -> R.string.your_home
    "Your home screens stay saved. Your schedules start again when you turn Home Modes back on." -> R.string.settings_feature_remove_modes
    "Your performance limit and Androidâs reduced-motion setting still take priority." -> R.string.your_performance_limit_and_android_s_reduced_motion_setting
    "Your performance limit and Android’s reduced-motion setting still take priority." -> R.string.your_performance_limit_and_android_s_reduced_motion_setting
    "Your photo" -> R.string.your_photo
    "Your recent apps are already shown above." -> R.string.your_recent_apps_are_already_shown_above
    "Your reusable text shelf" -> R.string.your_reusable_text_shelf
    "Your routines stay saved and continue to run." -> R.string.your_routines_stay_saved_and_continue_to_run
    "Your saved Google News topic will reset." -> R.string.settings_feature_reset_news
    "Your selected font stays active for KabirUI." -> R.string.your_selected_font_stays_active_for_kabirui
    "Your selected font stays active until you choose another one in Settings." -> R.string.settings_feature_keep_font
    "Your selected motion preset and tuning stay active in Settings." -> R.string.your_selected_motion_preset_and_tuning_stay_acti_5c5b34fd
    "Your useful places around the web." -> R.string.your_useful_places_around_the_web
    "Your wallpaper was applied, but home setup did not finish. Your choices are saved; tap Finish to retry." -> R.string.your_wallpaper_was_applied_but_home_setup_did_no_6f081a9e
    "Zoom" -> R.string.zoom
    "Zoom in, then drag to reframe" -> R.string.zoom_in_then_drag_to_reframe
    "[^A-Za-z0-9_-]" -> R.string.a_za_z0_9
    "\\\$letter" -> R.string.letter
    "^[A-Za-z0-9_-]{1,48}\$" -> R.string.a_za_z0_9_1_48
    "about device android version updates" -> R.string.about_device_android_version_updates
    "about support ko-fi instagram website" -> R.string.about_support_ko_fi_instagram_website
    "accent" -> R.string.accent_2
    "accessibility font screen reader" -> R.string.accessibility_font_screen_reader
    "accessibility scale high contrast larger buttons" -> R.string.accessibility_scale_high_contrast_larger_buttons
    "accounts sync google login" -> R.string.accounts_sync_google_login
    "admin1" -> R.string.admin1
    "alignment" -> R.string.alignment_2
    "app groups" -> R.string.pocket_content_app_groups
    "app\$index" -> R.string.app_index
    "app:\$provider" -> R.string.app_provider
    else -> null
}

@StringRes
private fun englishStringIdPart19(english: String): Int? = when (english) {
    "appCount" -> R.string.appcount
    "appLabel" -> R.string.applabel
    "application/json" -> R.string.application_json
    "application/octet-stream" -> R.string.application_octet_stream
    "application/zip" -> R.string.application_zip
    "applications uninstall permissions" -> R.string.applications_uninstall_permissions
    "apps" -> R.string.apps_2
    "apps " -> R.string.apps_3
    "badgeCounts" -> R.string.badgecounts
    "badgeEnabled" -> R.string.badgeenabled
    "badges" -> R.string.badges
    "balanced" -> R.string.balanced_2
    "battery" -> R.string.battery_3
    "battery phone watch earbuds trio connected devices" -> R.string.battery_phone_watch_earbuds_trio_connected_devices
    "battery power" -> R.string.battery_power
    "battery power saver charging" -> R.string.battery_power_saver_charging
    "beta" -> R.string.beta_3
    "bluetooth" -> R.string.bluetooth_2
    "bluetooth headphones connect" -> R.string.bluetooth_headphones_connect
    "body" -> R.string.body
    "bold" -> R.string.bold_2
    "both" -> R.string.both
    "bright" -> R.string.bright_2
    "browser" -> R.string.browser
    "build home layout" -> R.string.build_home_layout
    "builtin:" -> R.string.builtin
    "builtin:\$kind" -> R.string.builtin_kind
    "calculation" -> R.string.calculation
    "call" -> R.string.call
    "call " -> R.string.call_2
    "camera" -> R.string.camera_2
    "changelog" -> R.string.changelog
    "changelog release notes version whats new" -> R.string.changelog_release_notes_version_whats_new
    "checked" -> R.string.checked
    "chrome" -> R.string.chrome
    "city" -> R.string.city
    "classic" -> R.string.classic_2
    "clear search" -> R.string.tier_frost_off
    "clock" -> R.string.clock
    "clock weather temperature city format" -> R.string.clock_weather_temperature_city_format
    "clock weather time" -> R.string.clock_weather_time
    "cloudCover" -> R.string.cloudcover
    "code" -> R.string.code
    "collection_widget_\$kind" -> R.string.collection_widget_kind
    "collection_widget_edit_\$kind" -> R.string.collection_widget_edit_kind
    "color" -> R.string.color
    "columns" -> R.string.columns_2
    "communication" -> R.string.communication
    "compact" -> R.string.compact_2
    "condition" -> R.string.condition
    "config" -> R.string.config
    "contact_call_\$contactKey" -> R.string.contact_call_contactkey
    "contact_message_\$contactKey" -> R.string.contact_message_contactkey
    "contacts" -> R.string.contacts_2
    "content" -> R.string.pocket_content_generic
    "contrast" -> R.string.contrast
    "cool" -> R.string.cool_2
    "count" -> R.string.count_3
    "countdown" -> R.string.countdown_2
    "countdown event date time" -> R.string.countdown_event_date_time
    "country" -> R.string.country
    "current" -> R.string.current
    "custom" -> R.string.custom
    "d/M/yyyy" -> R.string.d_m_yyyy
    "daily" -> R.string.daily
    "data" -> R.string.data
    "date" -> R.string.date_2
    "date time clock timezone" -> R.string.date_time_clock_timezone
    "dateFormat" -> R.string.dateformat
    "day" -> R.string.countdown_unit_day
    "days" -> R.string.days_2
    "dd / MM / yyyy" -> R.string.dd_mm_yyyy
    "default launcher browser home" -> R.string.default_launcher_browser_home
    "density" -> R.string.density
    "description" -> R.string.description
    "detail" -> R.string.detail
    "detailScale" -> R.string.detailscale
    "dial" -> R.string.dial
    "dialer" -> R.string.dialer
    "division by zero" -> R.string.division_by_zero
    "done" -> R.string.done_2
    "double" -> R.string.str_double
    "down" -> R.string.down
    "drawer" -> R.string.drawer
    "drawer blur off" -> R.string.tier_blur_off
    "drawer blur on" -> R.string.tier_blur_on
    "drawer grid list hidden apps biometric most used" -> R.string.drawer_grid_list_hidden_apps_biometric_most_used
    "drawer-app" -> R.string.drawer_app
    "drawer_page_\$page" -> R.string.drawer_page_page
    "dynamic" -> R.string.dynamic
    "earbuds" -> R.string.earbuds_2
    "edit" -> R.string.edit_2
    "else" -> R.string.else_3
    "entry" -> R.string.entry
    "example-1" -> R.string.example_1
    "example-everyday" -> R.string.example_everyday
    "example-study" -> R.string.example_study
    "example-weekday" -> R.string.example_weekday
    "export import restore zip backup transfer" -> R.string.export_import_restore_zip_backup_transfer
    "fahrenheit" -> R.string.fahrenheit
    else -> null
}

@StringRes
private fun englishStringIdPart20(english: String): Int? = when (english) {
    "favorites" -> R.string.favorites
    "featureId" -> R.string.featureid
    "features" -> R.string.features
    "files" -> R.string.files_2
    "float" -> R.string.float_2
    "focus" -> R.string.focus_2
    "folder" -> R.string.folder_2
    "font typeface text labels widgets universal" -> R.string.font_typeface_text_labels_widgets_universal
    "font typeface text labels widgets universal optional feature" -> R.string.font_typeface_text_labels_widgets_universal_opti_e029d3d8
    "format" -> R.string.format
    "free" -> R.string.free
    "frosted" -> R.string.frosted
    "frosted search" -> R.string.tier_frost_on
    "gallery" -> R.string.gallery_2
    "games" -> R.string.games
    "gentle" -> R.string.gentle_2
    "gestures double tap swipe down up" -> R.string.gestures_double_tap_swipe_down_up
    "google" -> R.string.google
    "google news today headlines topics swipe" -> R.string.google_news_today_headlines_topics_swipe
    "google news today headlines topics swipe optional feature" -> R.string.google_news_today_headlines_topics_swipe_optiona_c0b7ba98
    "guid" -> R.string.guid
    "h:mm" -> R.string.h_mm
    "h:mm a" -> R.string.h_mm_a
    "hidden" -> R.string.hidden_2
    "home" -> R.string.home_2
    "home grid columns rows free placement lock accent wallpaper material you edit bar labels" -> R.string.home_grid_columns_rows_free_placement_lock_accen_e1989e35
    "home modes profiles schedules dock layout everyday" -> R.string.home_modes_profiles_schedules_dock_layout_everyday
    "home modes profiles schedules dock layout everyday optional feature" -> R.string.home_modes_profiles_schedules_dock_layout_everyd_47b9c365
    "hour" -> R.string.countdown_unit_hour
    "hourly" -> R.string.hourly
    "hourly forecast" -> R.string.hourly_forecast
    "hours" -> R.string.hours
    "href" -> R.string.href
    "http" -> R.string.http
    "https" -> R.string.https
    "humidity" -> R.string.humidity_2
    "humidity, wind and rain chance" -> R.string.humidity_wind_and_rain_chance
    "icon" -> R.string.icon
    "iconUri" -> R.string.iconuri
    "icons" -> R.string.icons_2
    "icons shape scale labels badges pack round squircle continuous" -> R.string.icons_shape_scale_labels_badges_pack_round_squir_eed541cb
    "image/*" -> R.string.image
    "image/jpeg" -> R.string.image_jpeg
    "invalid" -> R.string.invalid
    "item" -> R.string.item
    "items" -> R.string.pocket_content_items
    "jiggle" -> R.string.jiggle
    "kabirinvents.com" -> R.string.kabirinvents_com
    "kabirui" -> R.string.kabirui_2
    "kabirui market features tools modules" -> R.string.kabirui_market_features_tools_modules
    "kabirui-features.json" -> R.string.kabirui_features_json
    "kabirui-style-pack" -> R.string.kabirui_style_pack
    "keepCategories" -> R.string.keepcategories
    "keyboard input typing" -> R.string.keyboard_input_typing
    "label" -> R.string.label
    "labels" -> R.string.labels
    "language locale region" -> R.string.language_locale_region
    "language locale translation english chinese malay hindi indonesian spanish" -> R.string.settings_language_keywords
    "latitude" -> R.string.latitude
    "launch " -> R.string.launch
    "launcher" -> R.string.launcher
    "launcher default home setup introduction replay" -> R.string.launcher_default_home_setup_introduction_replay
    "leadingZero" -> R.string.leadingzero
    "left" -> R.string.left
    "level" -> R.string.level
    "link" -> R.string.link
    "location gps maps" -> R.string.location_gps_maps
    "locked" -> R.string.locked
    "longitude" -> R.string.longitude
    "manual" -> R.string.manual
    "market" -> R.string.market
    "market://details?id=com.nothing.smartcenter" -> R.string.market_details_id_com_nothing_smartcenter
    "maxItems" -> R.string.maxitems
    "media" -> R.string.media
    "message" -> R.string.message
    "message " -> R.string.message_2
    "messaging" -> R.string.messaging
    "minute" -> R.string.countdown_unit_minute
    "minutes" -> R.string.minutes
    "missing parenthesis" -> R.string.missing_parenthesis
    "mono" -> R.string.mono_2
    "motion animations transitions reduced" -> R.string.motion_animations_transitions_reduced
    "music" -> R.string.music_2
    "music app" -> R.string.music_app
    "music player controls playback album art spotify media" -> R.string.music_player_controls_playback_album_art_spotify_media
    "name" -> R.string.name_2
    "natural" -> R.string.natural_2
    "news" -> R.string.news
    "next" -> R.string.next
    "nextHours" -> R.string.nexthours
    "none" -> R.string.none
    "not an expression" -> R.string.not_an_expression
    "note" -> R.string.note_2
    "nothing ear (a)" -> R.string.nothing_ear_a
    "notification alerts badges" -> R.string.notification_alerts_badges
    "number" -> R.string.number
    "number required" -> R.string.number_required
    "opacity" -> R.string.opacity
    "open " -> R.string.open_2
    "optimized_shape_\$key" -> R.string.optimized_shape_key
    else -> null
}

@StringRes
private fun englishStringIdPart21(english: String): Int? = when (english) {
    "order" -> R.string.order
    "overrides" -> R.string.overrides
    "pack" -> R.string.pack
    "package" -> R.string.str_package
    "palette" -> R.string.palette
    "pause" -> R.string.pause_2
    "pending" -> R.string.pending
    "pendingPage" -> R.string.pendingpage
    "percent" -> R.string.percent
    "phone" -> R.string.phone_2
    "photos" -> R.string.photos
    "pinned" -> R.string.pinned_2
    "place" -> R.string.place_2
    "play" -> R.string.play
    "play " -> R.string.play_2
    "play store " -> R.string.play_store_2
    "power" -> R.string.power_2
    "power battery motion refresh rate performance" -> R.string.power_battery_motion_refresh_rate_performance
    "precipitation" -> R.string.precipitation
    "prepare setup" -> R.string.prepare_setup
    "preview" -> R.string.preview_2
    "previous" -> R.string.previous
    "privacy permissions dashboard" -> R.string.privacy_permissions_dashboard
    "profiles" -> R.string.profiles
    "protectHidden" -> R.string.protecthidden
    "pubDate" -> R.string.pubdate
    "pubdate" -> R.string.pubdate_2
    "published" -> R.string.published
    "query" -> R.string.query
    "quick" -> R.string.quick_2
    "quick apps favorites dock shortcuts most used apps" -> R.string.quick_apps_favorites_dock_shortcuts_most_used_apps
    "quick note voice microphone dictate speech" -> R.string.quick_note_voice_microphone_dictate_speech
    "quiet" -> R.string.quiet_2
    "rainChancePercent" -> R.string.rainchancepercent
    "rainSoon" -> R.string.rainsoon
    "recentCount" -> R.string.recentcount
    "recentIcons" -> R.string.recenticons
    "recent_count_\$count" -> R.string.recent_count_count
    "reduced" -> R.string.reduced
    "results" -> R.string.results
    "round" -> R.string.round_2
    "rows" -> R.string.rows_2
    "running" -> R.string.running
    "sample-apples" -> R.string.sample_apples
    "sample-birthday" -> R.string.sample_birthday
    "sample-bread" -> R.string.sample_bread
    "sample-date" -> R.string.sample_date
    "sample-habit" -> R.string.sample_habit
    "sample-link" -> R.string.sample_link
    "sample-map" -> R.string.sample_map
    "sample-milk" -> R.string.sample_milk
    "sample-note" -> R.string.sample_note
    "sample-note-2" -> R.string.sample_note_2
    "sample-read" -> R.string.sample_read
    "sample-reply" -> R.string.sample_reply
    "sample-stack" -> R.string.sample_stack
    "sample-thanks" -> R.string.sample_thanks
    "sample-walk" -> R.string.sample_walk
    "sample-water" -> R.string.sample_water
    "save setup preferences" -> R.string.save_setup_preferences
    "saved looks styles presets profiles layout drawer icon search gesture" -> R.string.saved_looks_styles_presets_profiles_layout_drawe_d61cb9cc
    "savedAt" -> R.string.savedat
    "scale" -> R.string.scale
    "score" -> R.string.score
    "screen brightness wallpaper refresh dark theme" -> R.string.screen_brightness_wallpaper_refresh_dark_theme
    "search" -> R.string.search_2
    "search contacts web google play store frosted recent files" -> R.string.search_contacts_web_google_play_store_frosted_re_76fa2ac5
    "search smart search bar quick search" -> R.string.search_smart_search_bar_quick_search
    "search web " -> R.string.search_web
    "search_contact_call_\$contactKey" -> R.string.search_contact_call_contactkey
    "search_contact_message_\$contactKey" -> R.string.search_contact_message_contactkey
    "security password lock fingerprint" -> R.string.security_password_lock_fingerprint
    "set system wallpaper" -> R.string.set_system_wallpaper
    "setting " -> R.string.setting
    "settings" -> R.string.settings_2
    "settings " -> R.string.settings_3
    "settings_optional_feature_disable_\$pendingId" -> R.string.settings_optional_feature_disable_pendingid
    "settings_optional_feature_row_\$optionalFeatureId" -> R.string.settings_optional_feature_row_optionalfeatureid
    "settings_optional_feature_toggle_\$optionalFeatureId" -> R.string.settings_optional_feature_toggle_optionalfeatureid
    "shape" -> R.string.shape
    "shimmer" -> R.string.shimmer
    "showAmPm" -> R.string.showampm
    "showBattery" -> R.string.showbattery
    "showCompleted" -> R.string.showcompleted
    "showCondition" -> R.string.showcondition
    "showDate" -> R.string.showdate
    "showDetails" -> R.string.showdetails
    "showHourlyForecast" -> R.string.showhourlyforecast
    "showLabel" -> R.string.showlabel
    "showLocation" -> R.string.showlocation
    "showMetrics" -> R.string.showmetrics
    "showMostUsed" -> R.string.showmostused
    "showSeconds" -> R.string.showseconds
    "showWeather" -> R.string.showweather
    "soft" -> R.string.soft_2
    "sort" -> R.string.sort
    "source" -> R.string.source
    "spacing" -> R.string.spacing
    "spot" -> R.string.spot
    "spotify" -> R.string.spotify
    else -> null
}

@StringRes
private fun englishStringIdPart22(english: String): Int? = when (english) {
    "Home changed" -> R.string.home_change_made
    "Undo" -> R.string.undo_home_change_action
    "Lock position" -> R.string.lock_position
    "Unlock position" -> R.string.unlock_position
    "This item’s position is locked." -> R.string.position_is_locked
    "Unlock items that do not fit this grid." -> R.string.locked_items_must_fit_grid
    "Delete page" -> R.string.delete_page
    "Unlock items on later pages before deleting this page." -> R.string.unlock_items_before_deleting_this_page
    "square" -> R.string.square_2
    "stable" -> R.string.stable
    "start " -> R.string.start
    "storage space disk memory" -> R.string.storage_space_disk_memory
    "streak" -> R.string.streak
    "studio_export_\$id" -> R.string.studio_export_id
    "studio_fine_tune_\$id" -> R.string.studio_fine_tune_id
    "studio_import_\$id" -> R.string.studio_import_id
    "studio_pack_status_\$id" -> R.string.studio_pack_status_id
    "studio_profile_name_\$id" -> R.string.studio_profile_name_id
    "studio_profile_save_confirm_\$id" -> R.string.studio_profile_save_confirm_id
    "studio_profiles_\$id" -> R.string.studio_profiles_id
    "studio_save_current_\$id" -> R.string.studio_save_current_id
    "studio_undo_\$id" -> R.string.studio_undo_id
    "styles presets profiles studios layout drawer icon search gesture look" -> R.string.styles_presets_profiles_studios_layout_drawer_ic_3f4abe09
    "subtitle" -> R.string.subtitle
    "sunrise" -> R.string.sunrise
    "sunset" -> R.string.sunset
    "system settings preferences" -> R.string.system_settings_preferences
    "tap to read" -> R.string.tap_to_read
    "target" -> R.string.target
    "targets" -> R.string.targets
    "tel:\$number" -> R.string.tel_number
    "temperature" -> R.string.temperature_2
    "template" -> R.string.template
    "text " -> R.string.text
    "text/*" -> R.string.text_2
    "textScale" -> R.string.textscale
    "time" -> R.string.time
    "time24" -> R.string.time24
    "timer" -> R.string.timer
    "timer focus pomodoro productivity" -> R.string.timer_focus_pomodoro_productivity
    "timezone" -> R.string.timezone
    "title" -> R.string.title
    "total" -> R.string.total
    "typeface" -> R.string.typeface
    "unavailable" -> R.string.battery_trio_unavailable
    "updated" -> R.string.updated
    "utilities" -> R.string.utilities
    "value" -> R.string.value_2
    "version" -> R.string.version
    "view" -> R.string.view
    "volume ringtone audio vibration" -> R.string.volume_ringtone_audio_vibration
    "vpn network tunnel" -> R.string.vpn_network_tunnel
    "wallpaper gallery scene photo personal favorites market downloads" -> R.string.wallpaper_gallery_scene_photo_personal_favorites_7d742ce3
    "wallpaper market download packs catalog" -> R.string.wallpaper_market_download_packs_catalog
    "wallpaper scene photo personal favorites dusk" -> R.string.wallpaper_scene_photo_personal_favorites_dusk
    "wallpaper_tone_\$tone" -> R.string.wallpaper_tone_tone
    "warm" -> R.string.warm_2
    "watch" -> R.string.watch
    "watch ultra" -> R.string.watch_ultra_2
    "weather" -> R.string.weather_2
    "weather forecast temperature humidity wind rain sunrise sunset" -> R.string.weather_forecast_temperature_humidity_wind_rain_08ddfa9e
    "web " -> R.string.web
    "webFirst" -> R.string.webfirst
    "web_suggestion_\$it" -> R.string.web_suggestion_it
    "web_suggestion_\$suggestion" -> R.string.web_suggestion_suggestion
    "web_suggestion_first_\$it" -> R.string.web_suggestion_first_it
    "web_suggestion_first_\$suggestion" -> R.string.web_suggestion_first_suggestion
    "what's new changelog version release notes kabirui" -> R.string.what_s_new_changelog_version_release_notes_kabirui
    "wi-fi" -> R.string.wi_fi_2
    "wide" -> R.string.wide_2
    "widget" -> R.string.widget
    "widget\$id" -> R.string.widget_id
    "wifi" -> R.string.wifi
    "wifi " -> R.string.wifi_2
    "wifi wireless internet network" -> R.string.wifi_wireless_internet_network
    "windDirection" -> R.string.winddirection
    "windGust" -> R.string.windgust
    "windSpeed" -> R.string.windspeed
    "www." -> R.string.www
    "yyyy-MM-dd" -> R.string.yyyy_mm_dd
    "yyyy-MM-dd'T'HH:mm" -> R.string.yyyy_mm_dd_t_hh_mm
    "} checked in" -> R.string.checked_in
    "} in a row" -> R.string.in_a_row
    "â  Morning reading" -> R.string.morning_reading
    "â  Study session" -> R.string.study_session
    "ð  Voice note" -> R.string.voice_note
    "★ Saved" -> R.string.saved
    "☆ Save" -> R.string.save_2
    "✓" -> R.string.str
    "✓  " -> R.string.str_2
    else -> null
}
