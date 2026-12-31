/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.resourceBundles

import io.quarkus.qute.i18n.MessageBundle

@Suppress("ktlint:standard:function-naming")
@MessageBundle
interface AppMessages {
  // Error page
  fun error_title(): String

  fun error_hint(): String

  fun error_openFlavormate(): String

  // Bring page
  fun bring_title(): String

  fun bring_hint1(): String

  fun bring_hint2(): String

  fun bring_promotion(input: String): String

  fun bring_promotionUrl(): String

  // Password Recovery
  fun passwordRecovery_title(): String

  fun passwordRecovery_hint(): String

  fun passwordRecovery_requirement1(): String

  fun passwordRecovery_requirement2(): String

  fun passwordRecovery_requirement3(): String

  fun passwordRecovery_requirement4(): String

  fun passwordRecovery_requirement5(): String

  fun passwordRecovery_requirementMet(): String

  fun passwordRecovery_newPassword(): String

  fun passwordRecovery_showPassword(): String

  fun passwordRecovery_savePassword(): String

  // Password Recovery - OK
  fun passwordRecoverySuccess_title(): String

  fun passwordRecoverySuccess_hint(): String

  // Links that were used, deleted or have expired
  fun linkInvalid_title(): String

  fun linkInvalid_hint(): String

  fun linkInvalid_recoveryHint(): String

  fun linkInvalid_registrationHint(): String

  // All mails
  fun mail_greeting(input: String): String

  fun mail_linkFallback(): String

  fun mail_automatic(): String

  // Password Recovery - Mail
  fun passwordRecoveryMail_subject(): String

  fun passwordRecoveryMail_title(): String

  fun passwordRecoveryMail_text(input: String): String

  fun passwordRecoveryMail_button(): String

  fun passwordRecoveryMail_notes(input: Long): String

  // Email address changed - Mail
  fun emailChangedMail_subject(): String

  fun emailChangedMail_title(): String

  fun emailChangedMail_text(input: String): String

  fun emailChangedMail_notYou(): String

  // Public Recipe
  fun recipe_prepTime(): String

  fun recipe_cookTime(): String

  fun recipe_restTime(): String

  fun recipe_durationDays(): String

  fun recipe_durationHours(): String

  fun recipe_durationMinutes(): String

  fun recipe_durationSeconds(): String

  fun recipe_ingredientsTitle(): String

  fun recipe_ingredientAmount(): String

  fun recipe_ingredient(): String

  fun recipe_servingLess(): String

  fun recipe_servingMore(): String

  fun recipe_instructionsTitle(): String

  fun recipe_categoriesTitle(): String

  fun recipe_tagsTitle(): String

  fun recipe_publishedTitle(): String

  fun recipe_openOriginal(): String

  fun recipe_openInApp(): String

  fun recipe_getApp(): String

  fun recipe_appHint(): String

  // Course
  fun course_appetizer(): String

  fun course_mainDish(): String

  fun course_dessert(): String

  fun course_sideDish(): String

  fun course_bakery(): String

  fun course_drink(): String

  // Diet
  fun diet_meat(): String

  fun diet_fish(): String

  fun diet_vegetarian(): String

  fun diet_vegan(): String

  // Verify Mail
  fun verifyMail_subject(): String

  fun verifyMail_title(): String

  fun verifyMail_text(): String

  fun verifyMail_button(): String

  fun verifyMail_notes(input: Long): String

  // Verify Mail - OK
  fun verifyMailSuccess_title(): String

  fun verifyMailSuccess_approval(): String

  fun verifyMailSuccess_login(): String
}
