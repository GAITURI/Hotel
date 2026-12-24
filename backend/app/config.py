from functools import lru_cache
from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    app_env: str = "development"
    database_url: str = ""
    firebase_project_id: str = ""
    firebase_database_url: str = ""
    firebase_service_account_json: str = ""
    payments_enabled: bool = False
    payment_provider: str = "stripe"
    stripe_secret_key: str = ""
    stripe_webhook_secret: str = ""
    default_currency: str = "kes"
    platform_country: str = "KE"
    platform_commission_bps: int | None = Field(default=None, ge=0, le=10_000)

    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    @property
    def stripe_ready(self) -> bool:
        return (
            self.payments_enabled
            and self.payment_provider.lower() == "stripe"
            and bool(self.stripe_secret_key)
            and bool(self.stripe_webhook_secret)
        )


@lru_cache
def get_settings() -> Settings:
    return Settings()


settings = get_settings()
