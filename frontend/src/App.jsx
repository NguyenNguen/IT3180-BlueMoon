import { ConfigProvider } from 'antd';
import viVN from 'antd/locale/vi_VN';
import { BrowserRouter } from 'react-router-dom';
import AppRoutes from './routes/AppRoutes';
import { blueMoonTheme } from './theme/theme';

export default function App() {
    return (
        <ConfigProvider theme={blueMoonTheme} locale={viVN}>
            <BrowserRouter>
                <AppRoutes />
            </BrowserRouter>
        </ConfigProvider>
    );
}
