package dev.uem.em.mgmt

import dev.uem.em.model.*

object Brands {
    val categories=listOf("Equipment","Apparel","Naming rights")
    /** The made-up company of each category. */
    val COMPANIES=listOf("Northwind Gear","Polaris Wear","Meridian Arena")
    fun group(industry: String)=when (industry) {
        "Peripherals","PC hardware","Gaming chairs" -> "Equipment"
        else -> industry
    }
    fun blocked(w: World,org: Org,industry: String): Boolean {
        val category=group(industry)
        return org.sponsors.any { it.untilSeason>=w.season && group(it.industry)==category && it.exclusive }
    }
    fun available(w: World,org: Org,index: Int) = index in categories.indices &&
        (index!=2 || org.venue>0) && org.sponsors.none { it.untilSeason>=w.season && group(it.industry)==categories[index] }

    fun offer(w: World,org: Org,index: Int): Sponsor {
        val name = COMPANIES[index]
        val fee = (Commerce.value(w,org)*listOf(.65,.5,.85)[index]).coerceAtLeast(1000.0)
        return Sponsor(name,fee,Market.firstSeason(w)+1,industry=categories[index],exclusive=true)
    }

    fun sign(w: World,org: Org,index: Int): Boolean {
        if (org.id!=w.userOrg || !Roles.can(w,"finance") || !available(w,org,index)) return false
        org.sponsors.add(offer(w,org,index))
        return true
    }
}
