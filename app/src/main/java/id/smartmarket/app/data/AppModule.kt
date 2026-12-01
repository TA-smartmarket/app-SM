package id.smartmarket.app.data

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton fun seed(@ApplicationContext context: Context): SeedData = SeedData(context)
    @Provides @Singleton fun database(@ApplicationContext context: Context): StoreDatabase = StoreDatabase.open(context)
    @Provides @Singleton fun payments(): PaymentRepository = DemoPaymentRepository()
    @Provides @Singleton fun settings(@ApplicationContext context: Context): SettingsStore = SettingsStore(context)
}
