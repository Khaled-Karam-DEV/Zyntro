"use client";

import React from "react";
import Link from "next/link";
import { Navbar } from "@/components/layout/Navbar";
import { Footer } from "@/components/layout/Footer";
import { useApp } from "@/context/AppContext";

const SECTIONS = {
  en: [
    {
      title: "Information we collect",
      body: "Zyntro collects account details you provide (name, email address, optional mobile number), saved delivery addresses, order records, and device security tokens needed to keep you signed in and deliver physical electronics orders across Egypt.",
    },
    {
      title: "How we use your data",
      body: "We use your information strictly to process orders, calculate delivery fees and installment schedules, send transactional email/SMS verification codes, prevent fraud, and improve catalog search relevance. We do not sell personal data.",
    },
    {
      title: "Payments and third parties",
      body: "Card and installment transactions are handled by PCI-compliant payment providers. Zyntro stores only masked transaction references, status, and installment snapshots — never raw card numbers or CVV codes.",
    },
    {
      title: "Your rights and account deletion",
      body: "You can permanently delete your account at any time from My Account on Web or the Account tab in the Zyntro mobile app. Deletion immediately anonymizes personal identifiers, removes saved addresses and social links, and revokes all active sessions while retaining legally required invoice entries.",
    },
    {
      title: "Security and retention",
      body: "Passwords are hashed with BCrypt, refresh tokens are stored as SHA-256 hashes, web sessions use HttpOnly cookies with CSRF header checks, and mobile tokens are stored in encrypted OS keychain/keystore storage.",
    },
  ],
  ar: [
    {
      title: "البيانات التي نجمعها",
      body: "تجمع Zyntro بيانات الحساب التي تقدمها (الاسم والبريد الإلكتروني ورقم الهاتف الاختياري) وعناوين التوصيل وسجلات الطلبات ورموز أمان الجلسة اللازمة لإبقاء حسابك متصلاً وتوصيل طلبات الإلكترونيات داخل مصر.",
    },
    {
      title: "كيف نستخدم بياناتك",
      body: "نستخدم بياناتك فقط لتنفيذ الطلبات وحساب رسوم التوصيل وخطط التقسيط وإرسال رموز التحقق ومنع الاحتيال وتحسين نتائج البحث. نحن لا نبيع بياناتك الشخصية لأي طرف.",
    },
    {
      title: "المدفوعات والأطراف الثالثة",
      body: "تتم معالجة مدفوعات البطاقات والتقسيط عبر مزودي دفع متوافقين مع معايير PCI. لا تحتفظ Zyntro بأرقام البطاقات الكاملة أو رموز CVV مطلقاً، بل فقط بمراجع المعاملة وحالتها.",
    },
    {
      title: "حقوقك وحذف الحساب",
      body: "يمكنك حذف حسابك نهائياً في أي وقت من صفحة الحساب على الموقع أو تطبيق الهاتف. يؤدي الحذف إلى إخفاء بياناتك الشخصية وحذف العناوين وروابط تسجيل الدخول الاجتماعي وإنهاء جميع الجلسات فوراً مع الاحتفاظ بالبيانات الفوترية المطلوبة نظامياً فقط.",
    },
    {
      title: "الأمان وحفظ البيانات",
      body: "يتم تشفير كلمات المرور باستخدام BCrypt وتخزين رموز التحديث كقيم SHA-256 واستخدام ملفات تعريف ارتباط HttpOnly على الويب وتخزين آمن مشفر على نظامي iOS وAndroid.",
    },
  ],
} as const;

export default function PrivacyPolicyPage() {
  const { locale, t } = useApp();
  const sections = locale === "ar" ? SECTIONS.ar : SECTIONS.en;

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
          {t.privacyPolicy}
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
