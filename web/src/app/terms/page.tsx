"use client";

import React from "react";
import Link from "next/link";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { useApp } from "@/context/AppContext";

const TERMS = {
  en: [
    {
      title: "Orders, pricing, and stock",
      body: "All prices are listed in Egyptian Pounds (EGP) using Western numerals (0-9). Stock availability and prices are re-validated at checkout in PostgreSQL. Online card and installment orders reserve stock for 15 minutes until payment confirmation.",
    },
    {
      title: "Delivery and store pickup",
      body: "Same-day and scheduled delivery estimates follow Africa/Cairo cutoffs (16:00, excluding Fridays). Heavy appliances may require scheduled white-glove delivery and carry branch-specific pickup eligibility.",
    },
    {
      title: "Returns, exchanges, and warranty",
      body: "Eligible products include a 14-day standard return window and 30-day defective exchange under Egyptian consumer protection guidelines, alongside official manufacturer or distributor warranty listed on each product page.",
    },
    {
      title: "Installments and partner sellers",
      body: "Monthly installment estimates are calculated transparently from active bank and BNPL plan terms. Partner seller offers clearly display warranty months, fulfillment responsibility, and final checkout totals.",
    },
    {
      title: "Account responsibility",
      body: "Customers must keep login credentials and OTP codes confidential. Misuse, automated abuse, or fraudulent orders may result in account suspension.",
    },
  ],
  ar: [
    {
      title: "الطلبات والأسعار والمخزون",
      body: "تُعرض جميع الأسعار بالجنيه المصري (EGP) بأرقام غربية (0-9). يتم التحقق من السعر والمخزون الفعلي عند إتمام الطلب، ويتم حجز مخزون الطلبات الإلكترونية والتقسيط لمدة 15 دقيقة حتى تأكيد الدفع.",
    },
    {
      title: "التوصيل والاستلام من الفرع",
      body: "تعتمد مواعيد التوصيل التقديرية على توقيت القاهرة (موعد القطع 16:00 مع استثناء يوم الجمعة). قد تتطلب الأجهزة الثقيلة تنسيق توصيل خاصاً وتختلف إمكانية الاستلام حسب الفرع.",
    },
    {
      title: "الاسترجاع والاستبدال والضمان",
      body: "تخضع المنتجات المؤهلة لسياسة استرجاع قياسية خلال 14 يوماً واستبدال للمنتجات المعيبة خلال 30 يوماً وفق ضوابط حماية المستهلك المصرية، مع ضمان الوكيل الرسمي الموضح بصفحة كل منتج.",
    },
    {
      title: "التقسيط وبائعو الشركاء",
      body: "تُحسب الأقساط الشهرية بشفافية بناءً على خطط البنوك وشركات التقسيط النشطة. توضح عروض البائعين المعتمدين مدة الضمان وجهة التجهيز والسعر النهائي قبل التأكيد.",
    },
    {
      title: "مسؤولية الحساب",
      body: "يتحمل المستخدم مسؤولية الحفاظ على سرية بيانات الدخول ورموز التحقق. قد يؤدي إساءة الاستخدام أو الطلبات الوهمية إلى تعليق الحساب.",
    },
  ],
} as const;

export default function TermsPage() {
  const { locale, t } = useApp();
  const sections = locale === "ar" ? TERMS.ar : TERMS.en;

  return (
    <div className="min-h-screen bg-[var(--bg-canvas)] text-[var(--text-primary)]">
      <Navbar />
      <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
        <Link
          href="/"
          className="text-xs font-medium text-[var(--text-secondary)] hover:text-[var(--text-primary)] transition-colors"
        >
          {t.legalBackHome}
        </Link>
        <h1 className="mt-3 text-2xl font-semibold tracking-tight sm:text-3xl">
          {t.termsOfService}
        </h1>
        <p className="mt-1 text-xs text-[var(--text-muted)]">{t.legalUpdatedLabel}</p>

        <div className="mt-6 space-y-4">
          {sections.map((section) => (
            <section
              key={section.title}
              className="rounded-[14px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-5"
            >
              <h2 className="text-base font-medium text-[var(--text-primary)]">{section.title}</h2>
              <p className="mt-2 text-sm leading-relaxed text-[var(--text-secondary)]">
                {section.body}
              </p>
            </section>
          ))}
        </div>
      </main>
      <Footer />
    </div>
  );
}
