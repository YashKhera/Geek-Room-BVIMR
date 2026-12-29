package com.example.data

private const val ROSTER_ID_PREFIX = "roster_"
private const val FIRESTORE_AUTO_ID_LENGTH = 20

fun newRosterId(autoId: String): String = ROSTER_ID_PREFIX + autoId

/**
 * True for people an admin typed into the roster who have no login of their own.
 * Older entries used a bare 20-character Firestore ID; Google sign-in UIDs are 28 characters.
 */
fun isRosterOnlyId(memberId: String): Boolean =
    memberId.startsWith(ROSTER_ID_PREFIX) || memberId.length == FIRESTORE_AUTO_ID_LENGTH

data class JoinRequest(
    val member: MemberProfile,
    val email: String,
    /** Roster entry with the same email, linked when the request is approved. */
    val rosterMatch: MemberProfile?
)

data class DuplicateMember(
    val member: MemberProfile,
    val email: String,
    val rosterEntry: MemberProfile
)

data class MemberReview(
    val joinRequests: List<JoinRequest> = emptyList(),
    val duplicates: List<DuplicateMember> = emptyList(),
    val removed: List<MemberProfile> = emptyList()
)

fun buildMemberReview(
    members: List<MemberProfile>,
    contacts: Map<String, MemberContact>
): MemberReview {
    fun emailOf(member: MemberProfile) = contacts[member.id]?.email.orEmpty().trim()

    val (roster, logins) = members.partition { isRosterOnlyId(it.id) }
    val rosterByEmail = roster
        .filter { it.statusEnum.hasAccess && emailOf(it).isNotEmpty() }
        .associateBy { emailOf(it).lowercase() }

    return MemberReview(
        joinRequests = logins
            .filter { it.statusEnum == MemberStatus.PENDING }
            .map { JoinRequest(it, emailOf(it), rosterByEmail[emailOf(it).lowercase()]) },
        duplicates = logins
            .filter { it.statusEnum.hasAccess }
            .mapNotNull { login ->
                rosterByEmail[emailOf(login).lowercase()]?.let { DuplicateMember(login, emailOf(login), it) }
            },
        removed = members.filter { it.statusEnum == MemberStatus.REMOVED }
    )
}

/**
 * Profile fields to write when a roster entry is merged into a login profile.
 * What the person filled in themselves wins; the roster fills the gaps. Tier, role and domain
 * come from the roster only while the login profile still has its sign-up defaults.
 */
fun mergedProfileFields(roster: MemberProfile, login: MemberProfile): Map<String, Any> {
    val hasDefaultRole = login.tierEnum == MemberTier.MEMBER && login.chapterRole == DEFAULT_CHAPTER_ROLE
    val position = if (hasDefaultRole) roster else login
    val status = when {
        login.statusEnum.hasAccess -> login.statusEnum
        roster.statusEnum.hasAccess -> roster.statusEnum
        else -> MemberStatus.ACTIVE
    }
    return mapOf(
        "tier" to position.tierEnum.name,
        "chapterRole" to position.chapterRole,
        "domain" to position.domainEnum.name,
        "leadDomain" to position.leadDomain,
        "status" to status.name,
        "yearBranch" to login.yearBranch.ifBlank { roster.yearBranch },
        "bio" to login.bio.ifBlank { roster.bio },
        "githubUrl" to login.githubUrl.ifBlank { roster.githubUrl },
        "linkedinUrl" to login.linkedinUrl.ifBlank { roster.linkedinUrl },
        "discordHandle" to login.discordHandle.ifBlank { roster.discordHandle },
        "skills" to login.skills.ifEmpty { roster.skills }
    )
}
