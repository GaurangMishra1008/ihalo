package com.fireframe.home;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;

// FireFrame Custom: the big clock of the "Rail + Control Center" design. A greeting, the hours over the
// minutes in heavy type (minutes in mint), the day and date beside them, and chips for the weather and
// the Bluetooth device that is connected.
final class BigClock {
    static final int MINT = 0xFF8FE3CF;

    final HomeScreen s;
    TextView greet, hh, mm, day, date, weatherChip, deviceChip;

    BigClock(HomeScreen s) {
        this.s = s;
        LinearLayout box = new LinearLayout(s.ctx);
        box.setOrientation(LinearLayout.VERTICAL);

        greet = new TextView(s.ctx);
        s.style(greet, 36, s.medium);
        greet.setAlpha(0.85f);
        shadow(greet);
        box.addView(greet, new LinearLayout.LayoutParams(-2, -2));

        LinearLayout row = new LinearLayout(s.ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout nums = new LinearLayout(s.ctx);
        nums.setOrientation(LinearLayout.VERTICAL);
        Typeface heavy = Typeface.create("sans-serif-black", Typeface.NORMAL);
        hh = new TextView(s.ctx);
        s.style(hh, 210, heavy);
        hh.setLetterSpacing(-0.04f);
        shadow(hh);
        nums.addView(hh, new LinearLayout.LayoutParams(-2, -2));
        mm = new TextView(s.ctx);
        s.style(mm, 210, heavy);
        mm.setLetterSpacing(-0.04f);
        mm.setTextColor(MINT);
        shadow(mm);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
        mlp.topMargin = -s.px(62);
        nums.addView(mm, mlp);
        row.addView(nums, new LinearLayout.LayoutParams(-2, -2));

        LinearLayout col = new LinearLayout(s.ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        day = new TextView(s.ctx);
        s.style(day, 56, s.semibold);
        shadow(day);
        col.addView(day, new LinearLayout.LayoutParams(-2, -2));
        date = new TextView(s.ctx);
        s.style(date, 32, s.medium);
        date.setAlpha(0.92f);
        shadow(date);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
        dlp.topMargin = s.px(10);
        col.addView(date, dlp);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
        clp.leftMargin = s.px(48);
        row.addView(col, clp);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, -2);
        rlp.topMargin = s.px(12);
        box.addView(row, rlp);

        LinearLayout chips = new LinearLayout(s.ctx);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        weatherChip = chip(0x1FFFFFFF);
        chips.addView(weatherChip, new LinearLayout.LayoutParams(-2, -2));
        deviceChip = chip(0x388FE3CF);
        LinearLayout.LayoutParams dcl = new LinearLayout.LayoutParams(-2, -2);
        dcl.leftMargin = s.px(14);
        chips.addView(deviceChip, dcl);
        LinearLayout.LayoutParams chl = new LinearLayout.LayoutParams(-2, -2);
        chl.topMargin = s.px(22);
        box.addView(chips, chl);

        s.base.addView(box, s.at(240, 140, -2, -2));
        setDevice(null);
    }

    void shadow(TextView t) {
        t.setShadowLayer(s.px(16), 0, s.px(2), 0x50000000);
    }

    TextView chip(int color) {
        TextView t = new TextView(s.ctx);
        s.style(t, 22, s.medium);
        t.setPadding(s.px(20), s.px(10), s.px(20), s.px(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(s.px(999));
        t.setBackground(bg);
        return t;
    }

    void update(boolean h24) {
        Date now = new Date();
        hh.setText(new SimpleDateFormat(h24 ? "HH" : "hh", L.locale()).format(now));
        mm.setText(new SimpleDateFormat("mm", L.locale()).format(now));
        day.setText(new SimpleDateFormat("EEEE", L.locale()).format(now));
        date.setText(new SimpleDateFormat("d MMMM", L.locale()).format(now));
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String part = h >= 5 && h < 12 ? "Good morning" : h >= 12 && h < 17 ? "Good afternoon" : h >= 17 && h < 22 ? "Good evening" : "Good night";
        String name = HomeScreen.demo ? "" : s.prefs.getString("user_name", "").trim(); // set by the iHalo setup app
        greet.setText(name.isEmpty() ? part : part + ", " + name);
        String w = Weather.line(s.prefs);
        weatherChip.setText(w.replace("  ", " · "));
        weatherChip.setVisibility(w.isEmpty() ? View.GONE : View.VISIBLE);
    }

    // The connected device's name in the mint chip, or no chip when nothing is connected.
    void setDevice(String name) {
        deviceChip.setText(name == null ? "" : name + " connected");
        deviceChip.setVisibility(name == null ? View.GONE : View.VISIBLE);
    }
}
