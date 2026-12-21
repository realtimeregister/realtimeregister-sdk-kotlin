package com.realtimeregister.kotlin.infrastructure

import com.squareup.moshi.FromJson
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import com.squareup.moshi.ToJson
import com.squareup.moshi.adapters.EnumJsonAdapter
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.lang.reflect.Type
import java.math.BigDecimal
import java.net.URI
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

internal object Serializer {
    /** Reads every answer, and writes a model for the cache. */
    val moshi: Moshi by lazy { builder(sending = false).build() }

    /**
     * Writes a request's body: the same as [moshi], except that an enum's `UNRECOGNIZED` - the
     * member a value this client does not know reads as - is refused, so a model read with one
     * cannot be sent back with it.
     */
    val requests: Moshi by lazy { builder(sending = true).build() }

    private fun builder(sending: Boolean): Moshi.Builder = enums(Moshi.Builder(), sending)
        .add(UntypedNumbers)
        .add(OffsetDateTimeAdapter)
        .add(ByteArrayAdapter)
        .add(BigDecimalAdapter)
        .add(URIAdapter)
        .add(Discriminated)
        .add(KotlinJsonAdapterFactory())

    /**
     * Every enum reads a value it does not know as its `UNRECOGNIZED`, rather than failing the
     * answer; [sending] refuses to write that member.
     */
    private fun enums(builder: Moshi.Builder, sending: Boolean): Moshi.Builder = builder
        .add(com.realtimeregister.kotlin.models.AcmeSubscriptionStatus::class.java, enum(com.realtimeregister.kotlin.models.AcmeSubscriptionStatus::class.java, com.realtimeregister.kotlin.models.AcmeSubscriptionStatus.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ApprovalType::class.java, enum(com.realtimeregister.kotlin.models.ApprovalType::class.java, com.realtimeregister.kotlin.models.ApprovalType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.BillableAction::class.java, enum(com.realtimeregister.kotlin.models.BillableAction::class.java, com.realtimeregister.kotlin.models.BillableAction.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.BrandTemplateName::class.java, enum(com.realtimeregister.kotlin.models.BrandTemplateName::class.java, com.realtimeregister.kotlin.models.BrandTemplateName.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.BulkPushBrandOption::class.java, enum(com.realtimeregister.kotlin.models.BulkPushBrandOption::class.java, com.realtimeregister.kotlin.models.BulkPushBrandOption.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.CaaRecordStatus::class.java, enum(com.realtimeregister.kotlin.models.CaaRecordStatus::class.java, com.realtimeregister.kotlin.models.CaaRecordStatus.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.CertificateFormat::class.java, enum(com.realtimeregister.kotlin.models.CertificateFormat::class.java, com.realtimeregister.kotlin.models.CertificateFormat.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.CertificateRequestLanguage::class.java, enum(com.realtimeregister.kotlin.models.CertificateRequestLanguage::class.java, com.realtimeregister.kotlin.models.CertificateRequestLanguage.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.CertificateStatus::class.java, enum(com.realtimeregister.kotlin.models.CertificateStatus::class.java, com.realtimeregister.kotlin.models.CertificateStatus.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.CertificateType::class.java, enum(com.realtimeregister.kotlin.models.CertificateType::class.java, com.realtimeregister.kotlin.models.CertificateType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ContactIntendedUsage::class.java, enum(com.realtimeregister.kotlin.models.ContactIntendedUsage::class.java, com.realtimeregister.kotlin.models.ContactIntendedUsage.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ContactRole::class.java, enum(com.realtimeregister.kotlin.models.ContactRole::class.java, com.realtimeregister.kotlin.models.ContactRole.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ContactScope::class.java, enum(com.realtimeregister.kotlin.models.ContactScope::class.java, com.realtimeregister.kotlin.models.ContactScope.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ContactStatus::class.java, enum(com.realtimeregister.kotlin.models.ContactStatus::class.java, com.realtimeregister.kotlin.models.ContactStatus.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ContactVerificationClaim::class.java, enum(com.realtimeregister.kotlin.models.ContactVerificationClaim::class.java, com.realtimeregister.kotlin.models.ContactVerificationClaim.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ContactVerificationMethod::class.java, enum(com.realtimeregister.kotlin.models.ContactVerificationMethod::class.java, com.realtimeregister.kotlin.models.ContactVerificationMethod.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ContactVerificationProof::class.java, enum(com.realtimeregister.kotlin.models.ContactVerificationProof::class.java, com.realtimeregister.kotlin.models.ContactVerificationProof.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ConversionCurrency::class.java, enum(com.realtimeregister.kotlin.models.ConversionCurrency::class.java, com.realtimeregister.kotlin.models.ConversionCurrency.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.CustomerFeature::class.java, enum(com.realtimeregister.kotlin.models.CustomerFeature::class.java, com.realtimeregister.kotlin.models.CustomerFeature.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.DcvType::class.java, enum(com.realtimeregister.kotlin.models.DcvType::class.java, com.realtimeregister.kotlin.models.DcvType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.DisclosedField::class.java, enum(com.realtimeregister.kotlin.models.DisclosedField::class.java, com.realtimeregister.kotlin.models.DisclosedField.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.DnsRecordType::class.java, enum(com.realtimeregister.kotlin.models.DnsRecordType::class.java, com.realtimeregister.kotlin.models.DnsRecordType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.DnsService::class.java, enum(com.realtimeregister.kotlin.models.DnsService::class.java, com.realtimeregister.kotlin.models.DnsService.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.DomainStatus::class.java, enum(com.realtimeregister.kotlin.models.DomainStatus::class.java, com.realtimeregister.kotlin.models.DomainStatus.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.GdprCategory::class.java, enum(com.realtimeregister.kotlin.models.GdprCategory::class.java, com.realtimeregister.kotlin.models.GdprCategory.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.Gender::class.java, enum(com.realtimeregister.kotlin.models.Gender::class.java, com.realtimeregister.kotlin.models.Gender.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.HostStatus::class.java, enum(com.realtimeregister.kotlin.models.HostStatus::class.java, com.realtimeregister.kotlin.models.HostStatus.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.IdnType::class.java, enum(com.realtimeregister.kotlin.models.IdnType::class.java, com.realtimeregister.kotlin.models.IdnType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.IpVersion::class.java, enum(com.realtimeregister.kotlin.models.IpVersion::class.java, com.realtimeregister.kotlin.models.IpVersion.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.Language::class.java, enum(com.realtimeregister.kotlin.models.Language::class.java, com.realtimeregister.kotlin.models.Language.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.NotificationRuleMethod::class.java, enum(com.realtimeregister.kotlin.models.NotificationRuleMethod::class.java, com.realtimeregister.kotlin.models.NotificationRuleMethod.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.NotificationSchedule::class.java, enum(com.realtimeregister.kotlin.models.NotificationSchedule::class.java, com.realtimeregister.kotlin.models.NotificationSchedule.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.PaymentMethod::class.java, enum(com.realtimeregister.kotlin.models.PaymentMethod::class.java, com.realtimeregister.kotlin.models.PaymentMethod.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.PostalInfoType::class.java, enum(com.realtimeregister.kotlin.models.PostalInfoType::class.java, com.realtimeregister.kotlin.models.PostalInfoType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.PremiumSupport::class.java, enum(com.realtimeregister.kotlin.models.PremiumSupport::class.java, com.realtimeregister.kotlin.models.PremiumSupport.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.PrivacyProtectSetting::class.java, enum(com.realtimeregister.kotlin.models.PrivacyProtectSetting::class.java, com.realtimeregister.kotlin.models.PrivacyProtectSetting.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ProcessStatus::class.java, enum(com.realtimeregister.kotlin.models.ProcessStatus::class.java, com.realtimeregister.kotlin.models.ProcessStatus.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ProviderNotificationObjectType::class.java, enum(com.realtimeregister.kotlin.models.ProviderNotificationObjectType::class.java, com.realtimeregister.kotlin.models.ProviderNotificationObjectType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ProviderType::class.java, enum(com.realtimeregister.kotlin.models.ProviderType::class.java, com.realtimeregister.kotlin.models.ProviderType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.PublicKeyAlgorithm::class.java, enum(com.realtimeregister.kotlin.models.PublicKeyAlgorithm::class.java, com.realtimeregister.kotlin.models.PublicKeyAlgorithm.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.RecursiveType::class.java, enum(com.realtimeregister.kotlin.models.RecursiveType::class.java, com.realtimeregister.kotlin.models.RecursiveType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.RegistryStatus::class.java, enum(com.realtimeregister.kotlin.models.RegistryStatus::class.java, com.realtimeregister.kotlin.models.RegistryStatus.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.RenewalOnTransfer::class.java, enum(com.realtimeregister.kotlin.models.RenewalOnTransfer::class.java, com.realtimeregister.kotlin.models.RenewalOnTransfer.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ResumeType::class.java, enum(com.realtimeregister.kotlin.models.ResumeType::class.java, com.realtimeregister.kotlin.models.ResumeType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.RiskStatus::class.java, enum(com.realtimeregister.kotlin.models.RiskStatus::class.java, com.realtimeregister.kotlin.models.RiskStatus.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.SiteLockLanguage::class.java, enum(com.realtimeregister.kotlin.models.SiteLockLanguage::class.java, com.realtimeregister.kotlin.models.SiteLockLanguage.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.SslProductFeature::class.java, enum(com.realtimeregister.kotlin.models.SslProductFeature::class.java, com.realtimeregister.kotlin.models.SslProductFeature.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.SslProductField::class.java, enum(com.realtimeregister.kotlin.models.SslProductField::class.java, com.realtimeregister.kotlin.models.SslProductField.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.SslProvider::class.java, enum(com.realtimeregister.kotlin.models.SslProvider::class.java, com.realtimeregister.kotlin.models.SslProvider.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.SslValidationType::class.java, enum(com.realtimeregister.kotlin.models.SslValidationType::class.java, com.realtimeregister.kotlin.models.SslValidationType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.TldFeature::class.java, enum(com.realtimeregister.kotlin.models.TldFeature::class.java, com.realtimeregister.kotlin.models.TldFeature.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.TransferAction::class.java, enum(com.realtimeregister.kotlin.models.TransferAction::class.java, com.realtimeregister.kotlin.models.TransferAction.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.TransferType::class.java, enum(com.realtimeregister.kotlin.models.TransferType::class.java, com.realtimeregister.kotlin.models.TransferType.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.ValidationStatus::class.java, enum(com.realtimeregister.kotlin.models.ValidationStatus::class.java, com.realtimeregister.kotlin.models.ValidationStatus.UNRECOGNIZED, sending))
        .add(com.realtimeregister.kotlin.models.WhoisExposure::class.java, enum(com.realtimeregister.kotlin.models.WhoisExposure::class.java, com.realtimeregister.kotlin.models.WhoisExposure.UNRECOGNIZED, sending))

    private fun <T : Enum<T>> enum(type: Class<T>, unrecognized: T, sending: Boolean): JsonAdapter<T> {
        val read = EnumJsonAdapter.create(type).withUnknownFallback(unrecognized)
        if (!sending) return read.nullSafe()
        return object : JsonAdapter<T>() {
            override fun fromJson(reader: JsonReader): T? = read.fromJson(reader)

            override fun toJson(writer: JsonWriter, value: T?) {
                require(value != unrecognized) { unrecognizedRefusal(type.simpleName) }
                read.toJson(writer, value)
            }
        }.nullSafe()
    }
}

/** The refusal of an `UNRECOGNIZED` enum value in a request, naming the enum. */
internal fun unrecognizedRefusal(enum: String): String =
    "this request carries $enum.UNRECOGNIZED, the member a value this client does not know reads as. " +
        "It is not a value the api accepts, so nothing was sent: set it to a real value"

private object OffsetDateTimeAdapter {
    @ToJson
    fun toJson(value: OffsetDateTime): String = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(value)

    @FromJson
    fun fromJson(value: String): OffsetDateTime = OffsetDateTime.parse(value, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
}

private object BigDecimalAdapter {
    @ToJson
    fun toJson(value: BigDecimal): String = value.toPlainString()

    @FromJson
    fun fromJson(value: String): BigDecimal = BigDecimal(value)
}

private object URIAdapter {
    @ToJson
    fun toJson(uri: URI): String = uri.toString()

    @FromJson
    fun fromJson(s: String): URI = URI.create(s)
}

/**
 * `format: byte`: the caller deals in bytes, the wire in base64. A ByteArray is written
 * base64 encoded and read decoded - strictly, a value that is not base64 fails the read.
 */
private object ByteArrayAdapter {
    @ToJson
    fun toJson(data: ByteArray): String = java.util.Base64.getEncoder().encodeToString(data)

    @FromJson
    fun fromJson(data: String): ByteArray =
        try {
            com.realtimeregister.kotlin.decodeBase64(data.toByteArray(Charsets.US_ASCII))
        } catch (notBase64: IllegalArgumentException) {
            throw JsonDataException("a format: byte value is not base64 (${notBase64.message})", notBase64)
        }
}

/**
 * A number in an untyped value (Process.command, Notification.payload) reads as a Long when it
 * is integral and a Double otherwise. Moshi's own adapter for Any reads every json number as a
 * Double, which turns a certificate id into 5.002134211E9 and a period of 12 into 12.0.
 */
private object UntypedNumbers : JsonAdapter.Factory {
    override fun create(type: Type, annotations: Set<Annotation>, moshi: Moshi): JsonAdapter<*>? {
        if (type != Any::class.java || annotations.isNotEmpty()) return null
        val standard = moshi.nextAdapter<Any>(this, type, annotations)
        return object : JsonAdapter<Any>() {
            override fun fromJson(reader: JsonReader): Any? = read(reader)

            override fun toJson(writer: JsonWriter, value: Any?) = standard.toJson(writer, value)
        }
    }

    private fun read(reader: JsonReader): Any? = when (reader.peek()) {
        JsonReader.Token.BEGIN_OBJECT -> {
            val entries = LinkedHashMap<String, Any?>()
            reader.beginObject()
            while (reader.hasNext()) entries[reader.nextName()] = read(reader)
            reader.endObject()
            entries
        }
        JsonReader.Token.BEGIN_ARRAY -> {
            val items = ArrayList<Any?>()
            reader.beginArray()
            while (reader.hasNext()) items.add(read(reader))
            reader.endArray()
            items
        }
        JsonReader.Token.NUMBER -> reader.nextString().let { it.toLongOrNull() ?: it.toDouble() }
        JsonReader.Token.STRING -> reader.nextString()
        JsonReader.Token.BOOLEAN -> reader.nextBoolean()
        JsonReader.Token.NULL -> reader.nextNull<Any>()
        else -> throw JsonDataException("unexpected ${reader.peek()} at ${reader.path}")
    }
}

/**
 * The base of a discriminated hierarchy (Notification, SrsError) reads as the subtype its
 * discriminator names. A value mapped to the base itself, an absent one, or one this client
 * does not know reads as the base, with the fields it declares: the api adds notification
 * types, and a client that refused one could never get past it in the queue. Writing goes
 * through the runtime class, so a subtype keeps its own fields.
 */
private object Discriminated : JsonAdapter.Factory {
    // each base: its discriminator property and the class each value maps to
    private val hierarchies: Map<Class<*>, Pair<String, Map<String, Class<*>>>> = mapOf(
        com.realtimeregister.kotlin.models.Notification::class.java to ("eventType" to mapOf(
            "ACMESubscriptionExpiryReportEvent" to com.realtimeregister.kotlin.models.AcmeSubscriptionExpiryReportNotification::class.java,
            "AbuseDomainEvent" to com.realtimeregister.kotlin.models.AbuseDomainNotification::class.java,
            "AutoDeleteDomainEvent" to com.realtimeregister.kotlin.models.DomainNotification::class.java,
            "AutoDeleteDomainFailedEvent" to com.realtimeregister.kotlin.models.DomainNotification::class.java,
            "AutoRenewDomainFailedEvent" to com.realtimeregister.kotlin.models.DomainNotification::class.java,
            "AutoUpdateDomainEvent" to com.realtimeregister.kotlin.models.AutoUpdateDomainNotification::class.java,
            "ChargeCustomerEvent" to com.realtimeregister.kotlin.models.ChargeCustomerNotification::class.java,
            "CreateACMESubscriptionEvent" to com.realtimeregister.kotlin.models.AcmeSubscriptionNotification::class.java,
            "CreateDomainEvent" to com.realtimeregister.kotlin.models.CreateDomainNotification::class.java,
            "CreateHostEvent" to com.realtimeregister.kotlin.models.HostNotification::class.java,
            "CreateSiteLockSiteEvent" to com.realtimeregister.kotlin.models.SiteLockNotification::class.java,
            "CreateZoneEvent" to com.realtimeregister.kotlin.models.DnsZoneNotification::class.java,
            "DTSDomainStatusChangedEvent" to com.realtimeregister.kotlin.models.DomainNotification::class.java,
            "DeleteACMESubscriptionEvent" to com.realtimeregister.kotlin.models.AcmeSubscriptionNotification::class.java,
            "DeleteDomainEvent" to com.realtimeregister.kotlin.models.DomainNotification::class.java,
            "DeleteHostEvent" to com.realtimeregister.kotlin.models.HostNotification::class.java,
            "DeleteSiteLockSiteEvent" to com.realtimeregister.kotlin.models.SiteLockNotification::class.java,
            "DepositEvent" to com.realtimeregister.kotlin.models.BillingNotification::class.java,
            "DnsZoneKeyRolloverEvent" to com.realtimeregister.kotlin.models.DnsZoneNotification::class.java,
            "DomainExpiryReportEvent" to com.realtimeregister.kotlin.models.DomainExpiryReportNotification::class.java,
            "InvalidBrandEvent" to com.realtimeregister.kotlin.models.InvalidBrandNotification::class.java,
            "NegativeBalanceEvent" to com.realtimeregister.kotlin.models.BillingNotification::class.java,
            "NegativeBalanceGrantedEvent" to com.realtimeregister.kotlin.models.BillingNotification::class.java,
            "PremiumDomainChangePriceEvent" to com.realtimeregister.kotlin.models.PremiumDomainChangePriceNotification::class.java,
            "ProviderBalanceEvent" to com.realtimeregister.kotlin.models.ProviderBalanceNotification::class.java,
            "RefundBillableEvent" to com.realtimeregister.kotlin.models.RefundBillableNotification::class.java,
            "RegistryNotifyEvent" to com.realtimeregister.kotlin.models.ProviderNotification::class.java,
            "RenewACMESubscriptionEvent" to com.realtimeregister.kotlin.models.AcmeSubscriptionNotification::class.java,
            "RenewDomainEvent" to com.realtimeregister.kotlin.models.RenewDomainNotification::class.java,
            "RenewSiteLockSiteEvent" to com.realtimeregister.kotlin.models.SiteLockNotification::class.java,
            "RenewSiteLockSiteFailedEvent" to com.realtimeregister.kotlin.models.SiteLockNotification::class.java,
            "RequestCertificateEvent" to com.realtimeregister.kotlin.models.SslCertificateNotification::class.java,
            "RestoreDomainEvent" to com.realtimeregister.kotlin.models.DomainNotification::class.java,
            "RevokeCertificateEvent" to com.realtimeregister.kotlin.models.SslCertificateNotification::class.java,
            "SSLCertificateExpiryReportEvent" to com.realtimeregister.kotlin.models.SslCertificateExpiryReportNotification::class.java,
            "SiteLockSiteRenewalReportEvent" to com.realtimeregister.kotlin.models.SiteLockSiteRenewalReportNotification::class.java,
            "SyncDomainEvent" to com.realtimeregister.kotlin.models.SyncDomainNotification::class.java,
            "SyncHostEvent" to com.realtimeregister.kotlin.models.SyncHostNotification::class.java,
            "TransferDomainEvent" to com.realtimeregister.kotlin.models.TransferDomainNotification::class.java,
            "UpdateACMESubscriptionEvent" to com.realtimeregister.kotlin.models.AcmeSubscriptionNotification::class.java,
            "UpdateContactEvent" to com.realtimeregister.kotlin.models.UpdateContactNotification::class.java,
            "UpdateCustomerEvent" to com.realtimeregister.kotlin.models.UpdateCustomerNotification::class.java,
            "UpdateDomainEvent" to com.realtimeregister.kotlin.models.DomainNotification::class.java,
            "UpdateHostEvent" to com.realtimeregister.kotlin.models.HostNotification::class.java,
            "UpdateSiteLockSiteEvent" to com.realtimeregister.kotlin.models.SiteLockNotification::class.java,
            "UpdateUserEvent" to com.realtimeregister.kotlin.models.UpdateUserNotification::class.java,
            "UpdateZoneEvent" to com.realtimeregister.kotlin.models.DnsZoneNotification::class.java,
            "UserPasswordResetEvent" to com.realtimeregister.kotlin.models.UserPasswordResetNotification::class.java,
            "ValidateACMESubscriptionEvent" to com.realtimeregister.kotlin.models.AcmeSubscriptionNotification::class.java,
            "ValidateContactEvent" to com.realtimeregister.kotlin.models.ValidateContactNotification::class.java,
            "WatermarkReachedEvent" to com.realtimeregister.kotlin.models.BillingNotification::class.java,
        )),
        com.realtimeregister.kotlin.models.Process::class.java to ("commandType" to mapOf(
            "ActivateCustomerCommand" to com.realtimeregister.kotlin.models.ActivateCustomerProcess::class.java,
            "ActivateUserCommand" to com.realtimeregister.kotlin.models.ActivateUserProcess::class.java,
            "AddContactRegistryPropertiesCommand" to com.realtimeregister.kotlin.models.AddContactRegistryPropertiesProcess::class.java,
            "AddWebAuthnCommand" to com.realtimeregister.kotlin.models.AddWebAuthnProcess::class.java,
            "AllotMarketingCreditCommand" to com.realtimeregister.kotlin.models.AllotMarketingCreditProcess::class.java,
            "AutoDeleteDomainCommand" to com.realtimeregister.kotlin.models.AutoDeleteDomainProcess::class.java,
            "AutoRenewDomainCommand" to com.realtimeregister.kotlin.models.AutoRenewDomainProcess::class.java,
            "AutoUpdateDomainCommand" to com.realtimeregister.kotlin.models.AutoUpdateDomainProcess::class.java,
            "BulkPushTransferCommand" to com.realtimeregister.kotlin.models.BulkPushTransferProcess::class.java,
            "ChargeCustomerCommand" to com.realtimeregister.kotlin.models.ChargeCustomerProcess::class.java,
            "CreateACMESubscriptionCommand" to com.realtimeregister.kotlin.models.CreateACMESubscriptionProcess::class.java,
            "CreateApiKeyCommand" to com.realtimeregister.kotlin.models.CreateApiKeyProcess::class.java,
            "CreateBrandCommand" to com.realtimeregister.kotlin.models.CreateBrandProcess::class.java,
            "CreateContactCommand" to com.realtimeregister.kotlin.models.CreateContactProcess::class.java,
            "CreateCustomerCommand" to com.realtimeregister.kotlin.models.CreateCustomerProcess::class.java,
            "CreateDepositCommand" to com.realtimeregister.kotlin.models.CreateDepositProcess::class.java,
            "CreateDomainCommand" to com.realtimeregister.kotlin.models.CreateDomainProcess::class.java,
            "CreateHmacKeyCommand" to com.realtimeregister.kotlin.models.CreateHmacKeyProcess::class.java,
            "CreateHostCommand" to com.realtimeregister.kotlin.models.CreateHostProcess::class.java,
            "CreateNotificationRuleCommand" to com.realtimeregister.kotlin.models.CreateNotificationRuleProcess::class.java,
            "CreateNotificationScheduleCommand" to com.realtimeregister.kotlin.models.CreateNotificationScheduleProcess::class.java,
            "CreateRecoveryKeysCommand" to com.realtimeregister.kotlin.models.CreateRecoveryKeysProcess::class.java,
            "CreateSiteLockAccountCommand" to com.realtimeregister.kotlin.models.CreateSiteLockAccountProcess::class.java,
            "CreateSiteLockSiteCommand" to com.realtimeregister.kotlin.models.CreateSiteLockSiteProcess::class.java,
            "CreateTemplateCommand" to com.realtimeregister.kotlin.models.CreateTemplateProcess::class.java,
            "CreateUserCommand" to com.realtimeregister.kotlin.models.CreateUserProcess::class.java,
            "CreateUserRoleCommand" to com.realtimeregister.kotlin.models.CreateUserRoleProcess::class.java,
            "CreateZoneCommand" to com.realtimeregister.kotlin.models.CreateZoneProcess::class.java,
            "CreditPaymentCommand" to com.realtimeregister.kotlin.models.CreditPaymentProcess::class.java,
            "DeactivateCustomerCommand" to com.realtimeregister.kotlin.models.DeactivateCustomerProcess::class.java,
            "DeactivateMFACommand" to com.realtimeregister.kotlin.models.DeactivateMFAProcess::class.java,
            "DeactivateTOTPCommand" to com.realtimeregister.kotlin.models.DeactivateTOTPProcess::class.java,
            "DeactivateUserCommand" to com.realtimeregister.kotlin.models.DeactivateUserProcess::class.java,
            "DeleteACMESubscriptionCommand" to com.realtimeregister.kotlin.models.DeleteACMESubscriptionProcess::class.java,
            "DeleteApiKeyCommand" to com.realtimeregister.kotlin.models.DeleteApiKeyProcess::class.java,
            "DeleteBrandCommand" to com.realtimeregister.kotlin.models.DeleteBrandProcess::class.java,
            "DeleteContactCommand" to com.realtimeregister.kotlin.models.DeleteContactProcess::class.java,
            "DeleteContactRegistryAccountCommand" to com.realtimeregister.kotlin.models.DeleteContactRegistryAccountProcess::class.java,
            "DeleteDomainCommand" to com.realtimeregister.kotlin.models.DeleteDomainProcess::class.java,
            "DeleteHostCommand" to com.realtimeregister.kotlin.models.DeleteHostProcess::class.java,
            "DeleteNotificationRuleCommand" to com.realtimeregister.kotlin.models.DeleteNotificationRuleProcess::class.java,
            "DeleteNotificationScheduleCommand" to com.realtimeregister.kotlin.models.DeleteNotificationScheduleProcess::class.java,
            "DeleteSiteLockAccountCommand" to com.realtimeregister.kotlin.models.DeleteSiteLockAccountProcess::class.java,
            "DeleteSiteLockSiteCommand" to com.realtimeregister.kotlin.models.DeleteSiteLockSiteProcess::class.java,
            "DeleteTemplateCommand" to com.realtimeregister.kotlin.models.DeleteTemplateProcess::class.java,
            "DeleteUserRoleCommand" to com.realtimeregister.kotlin.models.DeleteUserRoleProcess::class.java,
            "DeleteWebAuthnCommand" to com.realtimeregister.kotlin.models.DeleteWebAuthnProcess::class.java,
            "DeleteZoneCommand" to com.realtimeregister.kotlin.models.DeleteZoneProcess::class.java,
            "ImportCertificateCommand" to com.realtimeregister.kotlin.models.ImportCertificateProcess::class.java,
            "IncomingTransferDomainCommand" to com.realtimeregister.kotlin.models.IncomingTransferDomainProcess::class.java,
            "InternalOutgoingTransferDomainCommand" to com.realtimeregister.kotlin.models.InternalOutgoingTransferDomainProcess::class.java,
            "InternalTransferDomainCommand" to com.realtimeregister.kotlin.models.InternalTransferDomainProcess::class.java,
            "KeyRolloverZoneCommand" to com.realtimeregister.kotlin.models.KeyRolloverZoneProcess::class.java,
            "NegativeBalanceReachedCommand" to com.realtimeregister.kotlin.models.NegativeBalanceReachedProcess::class.java,
            "OutgoingTransferDomainCommand" to com.realtimeregister.kotlin.models.OutgoingTransferDomainProcess::class.java,
            "PushTransferDomainCommand" to com.realtimeregister.kotlin.models.PushTransferDomainProcess::class.java,
            "ReissueCertificateCommand" to com.realtimeregister.kotlin.models.ReissueCertificateProcess::class.java,
            "RenewACMESubscriptionCommand" to com.realtimeregister.kotlin.models.RenewACMESubscriptionProcess::class.java,
            "RenewCertificateCommand" to com.realtimeregister.kotlin.models.RenewCertificateProcess::class.java,
            "RenewDomainCommand" to com.realtimeregister.kotlin.models.RenewDomainProcess::class.java,
            "RenewSiteLockSiteCommand" to com.realtimeregister.kotlin.models.RenewSiteLockSiteProcess::class.java,
            "RequestCertificateCommand" to com.realtimeregister.kotlin.models.RequestCertificateProcess::class.java,
            "ResetSiteLockAccountPasswordCommand" to com.realtimeregister.kotlin.models.ResetSiteLockAccountPasswordProcess::class.java,
            "ResetUserPasswordCommand" to com.realtimeregister.kotlin.models.ResetUserPasswordProcess::class.java,
            "RestoreDomainCommand" to com.realtimeregister.kotlin.models.RestoreDomainProcess::class.java,
            "RevokeCertificateCommand" to com.realtimeregister.kotlin.models.RevokeCertificateProcess::class.java,
            "RevokeCustomerCommand" to com.realtimeregister.kotlin.models.RevokeCustomerProcess::class.java,
            "SetCustomerMinimumDepositAmountCommand" to com.realtimeregister.kotlin.models.SetCustomerMinimumDepositAmountProcess::class.java,
            "SetCustomerWatermarksCommand" to com.realtimeregister.kotlin.models.SetCustomerWatermarksProcess::class.java,
            "SetNegativeBalanceCommand" to com.realtimeregister.kotlin.models.SetNegativeBalanceProcess::class.java,
            "SetupTOTPCommand" to com.realtimeregister.kotlin.models.SetupTOTPProcess::class.java,
            "SignCustomerContractCommand" to com.realtimeregister.kotlin.models.SignCustomerContractProcess::class.java,
            "SplitContactCommand" to com.realtimeregister.kotlin.models.SplitContactProcess::class.java,
            "SyncContactCommand" to com.realtimeregister.kotlin.models.SyncContactProcess::class.java,
            "SyncDomainCommand" to com.realtimeregister.kotlin.models.SyncDomainProcess::class.java,
            "SyncHostCommand" to com.realtimeregister.kotlin.models.SyncHostProcess::class.java,
            "UpdateACMESubscriptionCommand" to com.realtimeregister.kotlin.models.UpdateACMESubscriptionProcess::class.java,
            "UpdateBrandCommand" to com.realtimeregister.kotlin.models.UpdateBrandProcess::class.java,
            "UpdateBrandTemplateCommand" to com.realtimeregister.kotlin.models.UpdateBrandTemplateProcess::class.java,
            "UpdateContactCommand" to com.realtimeregister.kotlin.models.UpdateContactProcess::class.java,
            "UpdateContactRegistryPropertiesCommand" to com.realtimeregister.kotlin.models.UpdateContactRegistryPropertiesProcess::class.java,
            "UpdateCustomerCommand" to com.realtimeregister.kotlin.models.UpdateCustomerProcess::class.java,
            "UpdateDomainCommand" to com.realtimeregister.kotlin.models.UpdateDomainProcess::class.java,
            "UpdateHostCommand" to com.realtimeregister.kotlin.models.UpdateHostProcess::class.java,
            "UpdateNotificationRuleCommand" to com.realtimeregister.kotlin.models.UpdateNotificationRuleProcess::class.java,
            "UpdateNotificationScheduleCommand" to com.realtimeregister.kotlin.models.UpdateNotificationScheduleProcess::class.java,
            "UpdatePrivacyContactCommand" to com.realtimeregister.kotlin.models.UpdatePrivacyContactProcess::class.java,
            "UpdateSiteLockSiteCommand" to com.realtimeregister.kotlin.models.UpdateSiteLockSiteProcess::class.java,
            "UpdateTemplateCommand" to com.realtimeregister.kotlin.models.UpdateTemplateProcess::class.java,
            "UpdateUserCommand" to com.realtimeregister.kotlin.models.UpdateUserProcess::class.java,
            "UpdateUserRoleCommand" to com.realtimeregister.kotlin.models.UpdateUserRoleProcess::class.java,
            "UpdateZoneCommand" to com.realtimeregister.kotlin.models.UpdateZoneProcess::class.java,
            "ValidateACMESubscriptionCommand" to com.realtimeregister.kotlin.models.ValidateACMESubscriptionProcess::class.java,
            "ValidateContactCommand" to com.realtimeregister.kotlin.models.ValidateContactProcess::class.java,
        )),
        com.realtimeregister.kotlin.models.SrsError::class.java to ("type" to mapOf(
            "AuthcodeInvalidError" to com.realtimeregister.kotlin.models.AuthcodeInvalidDetails::class.java,
            "BillableAcknowledgmentNeededException" to com.realtimeregister.kotlin.models.BillableAcknowledgmentNeededDetails::class.java,
            "ConstraintViolationException" to com.realtimeregister.kotlin.models.ConstraintViolationDetails::class.java,
            "ContactUpdateValidationError" to com.realtimeregister.kotlin.models.ContactUpdateValidationDetails::class.java,
            "DepositTooSmallException" to com.realtimeregister.kotlin.models.DepositTooSmallDetails::class.java,
            "DnsConfigurationException" to com.realtimeregister.kotlin.models.DnsConfigurationDetails::class.java,
            "InsufficientCreditException" to com.realtimeregister.kotlin.models.InsufficientCreditDetails::class.java,
            "InternalSRSError" to com.realtimeregister.kotlin.models.InternalSRSDetails::class.java,
            "InvalidCSRException" to com.realtimeregister.kotlin.models.InvalidCSRDetails::class.java,
            "InvalidMessage" to com.realtimeregister.kotlin.models.InvalidMessage::class.java,
            "NoContractException" to com.realtimeregister.kotlin.models.NoContractDetails::class.java,
            "ObjectDoesNotExist" to com.realtimeregister.kotlin.models.ObjectDoesNotExist::class.java,
            "ObjectExists" to com.realtimeregister.kotlin.models.ObjectExists::class.java,
            "ObjectStatusProhibitsOperation" to com.realtimeregister.kotlin.models.ObjectStatusProhibitsOperation::class.java,
            "ProcessError" to com.realtimeregister.kotlin.models.ProcessDetails::class.java,
            "ProcessStatusProhibitsResume" to com.realtimeregister.kotlin.models.ProcessStatusProhibitsResume::class.java,
            "ProviderConnectionError" to com.realtimeregister.kotlin.models.ProviderConnectionDetails::class.java,
            "ProviderUnavailable" to com.realtimeregister.kotlin.models.ProviderUnavailable::class.java,
            "UnrecognizedPropertyException" to com.realtimeregister.kotlin.models.UnrecognizedPropertyDetails::class.java,
            "UnsupportedTld" to com.realtimeregister.kotlin.models.UnsupportedTld::class.java,
            "ValidationError" to com.realtimeregister.kotlin.models.ValidationDetails::class.java,
        )),
    )

    override fun create(type: Type, annotations: Set<Annotation>, moshi: Moshi): JsonAdapter<*>? {
        if (annotations.isNotEmpty()) return null
        val base = type as? Class<*> ?: return null
        val (property, subtypes) = hierarchies[base] ?: return null
        // the base's own adapter, from the factories after this one: handing a value mapped
        // to the base back to moshi.adapter(base) would land here again, forever
        val own = moshi.nextAdapter<Any>(this, type, annotations)
        return object : JsonAdapter<Any>() {
            override fun fromJson(reader: JsonReader): Any? {
                val label = reader.peekJson().use { label(it, property) }
                // a mapping can name a class outside this base (a Sparse* copy of the base
                // keeps the full types' mapping): that reads as the base too
                val subtype = subtypes[label]?.takeIf { it != base && base.isAssignableFrom(it) }
                return if (subtype == null) own.fromJson(reader) else moshi.adapter<Any>(subtype).fromJson(reader)
            }

            override fun toJson(writer: JsonWriter, value: Any?) {
                if (value == null || value.javaClass == base) own.toJson(writer, value)
                else moshi.adapter<Any>(value.javaClass).toJson(writer, value)
            }
        }.nullSafe()
    }

    // the discriminator's value, read off a peek so the reader itself stays at the object
    private fun label(reader: JsonReader, property: String): String? {
        if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) return null
        reader.beginObject()
        while (reader.hasNext()) {
            if (reader.nextName() == property && reader.peek() == JsonReader.Token.STRING) return reader.nextString()
            reader.skipValue()
        }
        return null
    }
}
