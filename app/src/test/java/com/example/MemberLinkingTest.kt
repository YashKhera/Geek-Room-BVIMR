package com.example

import com.example.data.MemberContact
import com.example.data.MemberProfile
import com.example.data.buildMemberReview
import com.example.data.isRosterOnlyId
import com.example.data.mergedProfileFields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberLinkingTest {
  private val uid = "u".repeat(28)
  private val legacyRosterId = "r".repeat(20)
  private val roster = MemberProfile(
    id = legacyRosterId, displayName = "Asha", tier = "CORE", chapterRole = "App Lead",
    domain = "APP_DEV", bio = "Roster bio", skills = listOf("Kotlin")
  )
  private val login = MemberProfile(id = uid, displayName = "Asha V", status = "PENDING")

  private fun contacts(vararg pairs: Pair<String, String>) =
    pairs.associate { (id, email) -> id to MemberContact(id = id, email = email) }

  @Test
  fun `roster ids are told apart from login ids`() {
    assertTrue(isRosterOnlyId("roster_abc"))
    assertTrue(isRosterOnlyId(legacyRosterId))
    assertFalse(isRosterOnlyId(uid))
  }

  @Test
  fun `join request matches roster entry by email ignoring case`() {
    val review = buildMemberReview(
      listOf(roster, login), contacts(uid to "Asha@x.com", legacyRosterId to "asha@X.com ")
    )
    assertEquals(legacyRosterId, review.joinRequests.single().rosterMatch?.id)
    assertTrue(review.duplicates.isEmpty())
  }

  @Test
  fun `blank emails never match`() {
    val review = buildMemberReview(listOf(roster, login), emptyMap())
    assertNull(review.joinRequests.single().rosterMatch)
  }

  @Test
  fun `approved login with a leftover roster entry is a duplicate`() {
    val review = buildMemberReview(
      listOf(roster, login.copy(status = "ACTIVE")), contacts(uid to "a@x.com", legacyRosterId to "a@x.com")
    )
    assertEquals(legacyRosterId, review.duplicates.single().rosterEntry.id)
    assertTrue(review.joinRequests.isEmpty())
  }

  @Test
  fun `merge takes position from roster but keeps what the person wrote`() {
    val merged = mergedProfileFields(roster, login.copy(bio = "My bio"))
    assertEquals("CORE", merged["tier"])
    assertEquals("App Lead", merged["chapterRole"])
    assertEquals("ACTIVE", merged["status"])
    assertEquals("My bio", merged["bio"])
    assertEquals(listOf("Kotlin"), merged["skills"])
  }

  @Test
  fun `merge does not demote someone who already has a role`() {
    val lead = login.copy(status = "ACTIVE", tier = "CREW", chapterRole = "Design Lead", domain = "UI_UX")
    val merged = mergedProfileFields(roster, lead)
    assertEquals("CREW", merged["tier"])
    assertEquals("Design Lead", merged["chapterRole"])
    assertEquals("UI_UX", merged["domain"])
  }
}
