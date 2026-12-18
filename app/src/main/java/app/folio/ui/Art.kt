package app.folio.ui

import app.folio.R

/** Drawables cut from the Codex sheets (written by tools/art_kt.py – do not edit by hand). */
object Art {
    /** Six frames per book kind: calm, delighted, eating, asleep, remembering, sulking. */
    val book = mapOf(
        "elder" to intArrayOf(R.drawable.book_elder_0, R.drawable.book_elder_1, R.drawable.book_elder_2, R.drawable.book_elder_3, R.drawable.book_elder_4, R.drawable.book_elder_5),
        "wander" to intArrayOf(R.drawable.book_wander_0, R.drawable.book_wander_1, R.drawable.book_wander_2, R.drawable.book_wander_3, R.drawable.book_wander_4, R.drawable.book_wander_5),
        "ledger" to intArrayOf(R.drawable.book_ledger_0, R.drawable.book_ledger_1, R.drawable.book_ledger_2, R.drawable.book_ledger_3, R.drawable.book_ledger_4, R.drawable.book_ledger_5),
        "dream" to intArrayOf(R.drawable.book_dream_0, R.drawable.book_dream_1, R.drawable.book_dream_2, R.drawable.book_dream_3, R.drawable.book_dream_4, R.drawable.book_dream_5),
        "pocket" to intArrayOf(R.drawable.book_pocket_0, R.drawable.book_pocket_1, R.drawable.book_pocket_2, R.drawable.book_pocket_3, R.drawable.book_pocket_4, R.drawable.book_pocket_5),
        "cook" to intArrayOf(R.drawable.book_cook_0, R.drawable.book_cook_1, R.drawable.book_cook_2, R.drawable.book_cook_3, R.drawable.book_cook_4, R.drawable.book_cook_5),
    )
    val paper = mapOf(
        "elder" to R.drawable.paper_elder,
        "wander" to R.drawable.paper_wander,
        "ledger" to R.drawable.paper_ledger,
        "dream" to R.drawable.paper_dream,
        "pocket" to R.drawable.paper_pocket,
        "cook" to R.drawable.paper_cook,
    )
    val vignette = intArrayOf(R.drawable.v_0, R.drawable.v_1, R.drawable.v_2, R.drawable.v_3, R.drawable.v_4, R.drawable.v_5, R.drawable.v_6, R.drawable.v_7, R.drawable.v_8, R.drawable.v_9, R.drawable.v_10, R.drawable.v_11, R.drawable.v_12, R.drawable.v_13, R.drawable.v_14, R.drawable.v_15, R.drawable.v_16, R.drawable.v_17, R.drawable.v_18, R.drawable.v_19, R.drawable.v_20, R.drawable.v_21, R.drawable.v_22, R.drawable.v_23)
    val tool = intArrayOf(R.drawable.t_0, R.drawable.t_1, R.drawable.t_2, R.drawable.t_3, R.drawable.t_4, R.drawable.t_5, R.drawable.t_6, R.drawable.t_7, R.drawable.t_8, R.drawable.t_9, R.drawable.t_10, R.drawable.t_11, R.drawable.t_12, R.drawable.t_13, R.drawable.t_14, R.drawable.t_15)
    val ui = intArrayOf(R.drawable.u_0, R.drawable.u_1, R.drawable.u_2, R.drawable.u_3, R.drawable.u_4, R.drawable.u_5, R.drawable.u_6, R.drawable.u_7, R.drawable.u_8, R.drawable.u_9, R.drawable.u_10, R.drawable.u_11)
    /** Book card icons: open, postcard, fields, dress, feed, name, kind, nature, likes, bound, now, holds. */
    val card = intArrayOf(R.drawable.c_0, R.drawable.c_1, R.drawable.c_2, R.drawable.c_3, R.drawable.c_4, R.drawable.c_5, R.drawable.c_6, R.drawable.c_7, R.drawable.c_8, R.drawable.c_9, R.drawable.c_10, R.drawable.c_11)
    val sticker = intArrayOf(R.drawable.s_0, R.drawable.s_1, R.drawable.s_2, R.drawable.s_3, R.drawable.s_4, R.drawable.s_5, R.drawable.s_6, R.drawable.s_7, R.drawable.s_8, R.drawable.s_9, R.drawable.s_10, R.drawable.s_11, R.drawable.s_12, R.drawable.s_13, R.drawable.s_14, R.drawable.s_15, R.drawable.s_16, R.drawable.s_17, R.drawable.s_18, R.drawable.s_19, R.drawable.s_20, R.drawable.s_21, R.drawable.s_22, R.drawable.s_23, R.drawable.s_24, R.drawable.s_25, R.drawable.s_26, R.drawable.s_27, R.drawable.s_28, R.drawable.s_29, R.drawable.s_30, R.drawable.s_31, R.drawable.s_32, R.drawable.s_33, R.drawable.s_34, R.drawable.s_35, R.drawable.s_36, R.drawable.s_37, R.drawable.s_38, R.drawable.s_39, R.drawable.s_40, R.drawable.s_41, R.drawable.s_42, R.drawable.s_43, R.drawable.s_44, R.drawable.s_45, R.drawable.s_46, R.drawable.s_47, R.drawable.s_48, R.drawable.s_49, R.drawable.s_50, R.drawable.s_51, R.drawable.s_52, R.drawable.s_53, R.drawable.s_54, R.drawable.s_55, R.drawable.s_56, R.drawable.s_57, R.drawable.s_58, R.drawable.s_59, R.drawable.s_60, R.drawable.s_61, R.drawable.s_62, R.drawable.s_63, R.drawable.s_64, R.drawable.s_65, R.drawable.s_66, R.drawable.s_67, R.drawable.s_68, R.drawable.s_69, R.drawable.s_70, R.drawable.s_71)
    val deco = intArrayOf(R.drawable.d_0, R.drawable.d_1, R.drawable.d_2, R.drawable.d_3, R.drawable.d_4, R.drawable.d_5, R.drawable.d_6, R.drawable.d_7, R.drawable.d_8, R.drawable.d_9, R.drawable.d_10, R.drawable.d_11, R.drawable.d_12, R.drawable.d_13, R.drawable.d_14, R.drawable.d_15)
    val head = intArrayOf(R.drawable.h_0, R.drawable.h_1, R.drawable.h_2, R.drawable.h_3, R.drawable.h_4, R.drawable.h_5)
    val initial = intArrayOf(R.drawable.i_0, R.drawable.i_1, R.drawable.i_2, R.drawable.i_3, R.drawable.i_4, R.drawable.i_5)
    val endpaper = intArrayOf(R.drawable.e_0, R.drawable.e_1, R.drawable.e_2, R.drawable.e_3, R.drawable.e_4, R.drawable.e_5)
    val frontis = intArrayOf(R.drawable.f_0, R.drawable.f_1, R.drawable.f_2, R.drawable.f_3, R.drawable.f_4, R.drawable.f_5)
    val photo = intArrayOf(R.drawable.p_0, R.drawable.p_1, R.drawable.p_2, R.drawable.p_3, R.drawable.p_4, R.drawable.p_5)
    val marker = R.drawable.mk_2
    val shelf = R.drawable.bg_shelf
    val desk = R.drawable.bg_desk
    val night = R.drawable.bg_night
    val dock = R.drawable.dock
}
