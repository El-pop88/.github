package com.secure.phantom.ui.adapter

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.secure.phantom.ui.fragment.*

/**
 * محول ViewPager الرئيسي
 */
class MainPagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = 4

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> SearchFragment()
            1 -> SpiderFragment()
            2 -> KnightFragment()
            3 -> SettingsFragment()
            else -> SearchFragment()
        }
    }
}
