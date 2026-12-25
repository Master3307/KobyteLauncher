docker build -t kobytelauncher/processtranslations .
FOR /F "tokens=* USEBACKQ" %%F IN (`docker create -t kobytelauncher/processtranslations`) DO (
SET IMAGE_ID=%%F
)

docker cp %IMAGE_ID%:/processTranslations/out ./out
